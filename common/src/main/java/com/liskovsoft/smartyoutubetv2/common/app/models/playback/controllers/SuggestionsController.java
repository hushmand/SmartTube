package com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers;

import android.text.TextUtils;
import android.util.Pair;

import androidx.core.content.ContextCompat;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.MediaItemService;
import com.liskovsoft.mediaserviceinterfaces.data.ChapterItem;
import com.liskovsoft.mediaserviceinterfaces.data.DislikeData;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.sharedutils.rx.RxHelper;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Playlist;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.VideoGroup;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.BasePlayerController;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerConstants;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.OptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.SeekBarSegment;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.ui.UiOptionItem;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.misc.BrowseProcessorManager;
import com.liskovsoft.smartyoutubetv2.common.misc.MediaServiceManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;
import io.reactivex.Observable;
import io.reactivex.disposables.Disposable;

import java.util.ArrayList;
import java.util.List;

public class SuggestionsController extends BasePlayerController {
    private static final String TAG = SuggestionsController.class.getSimpleName();
    private final List<Disposable> mActions = new ArrayList<>();
    private MediaItemService mMediaItemService;
    private ContentService mContentService;
    private BrowseProcessorManager mBrowseProcessor;
    private Video mNextSectionVideo;
    private int mFocusCount;
    private int mNextRetryCount;
    private List<ChapterItem> mChapters;
    private final Runnable mChapterHandler = this::startChapterNotificationServiceIfNeededInt;
    private static final int MAX_PLAYLIST_CONTINUATIONS = 20;
    private static final int CHAPTER_NOTIFICATION_Id = 565;
    private static final int SHORTS_PRELOAD_NUM = 3;
    private final List<Video> mShorts = new ArrayList<>(); // independent from the browse rows
    private MediaGroup mShortsGroup; // the last loaded page
    private Disposable mShortsAction;
    private boolean mIsNextShortPending;

    private interface OnVideoGroup {
        void onVideoGroup(VideoGroup group);
    }

    private interface OnMetadata {
        void onMetadata(MediaItemMetadata metadata);
    }

    @Override
    public void onInit() {
        mBrowseProcessor = new BrowseProcessorManager(getContext(), PlaybackPresenter.instance(getContext())::syncItem);
        mMediaItemService = YouTubeServiceManager.instance().getMediaItemService();
        mContentService = YouTubeServiceManager.instance().getContentService();
    }

    @Override
    public void onNewVideo(Video video) {
        // Remote control fix. Slow network fix. Suggestions may still be loading.
        // This could lead to changing current video info (title, id etc) to wrong one.
        disposeActions();
        mIsNextShortPending = false;
        if (!Helpers.containsIf(mShorts, item -> item == video)) { // not switched by the Shorts player
            clearShorts();
        }
        //mCurrentGroup = video.getGroup(); // disable garbage collected
        //appendNextSectionVideoIfNeeded(video); // ConcurrentModificationException error
    }

    /**
     * Improve video load time by running a fetch after load event
     */
    @Override
    public void onVideoLoaded(Video item) {
        loadSuggestions(item);

        if (isShortsFeed() && getShort(SHORTS_PRELOAD_NUM) == null) {
            loadMoreShorts();
        }
    }

    // Could make negative impact on the video load time.
    //@Override
    //public void onSourceChanged(Video item) {
    //    loadSuggestions(item);
    //}

    @Override
    public void onEngineReleased() {
        disposeActions();
    }

    @Override
    public void onFinish() {
        disposeActions();
        clearShorts();
    }

    @Override
    public void onScrollEnd(Video item) {
        if (item == null) {
            Log.e(TAG, "Can't scroll. Video is null.");
            return;
        }

        VideoGroup group = item.getGroup();

        continueGroup(group);
    }

    @Override
    public void onSuggestionItemClicked(Video item) {
        markAsQueueIfNeeded(item);
    }

    @Override
    public void onControlsShown(boolean shown) {
        if (shown) {
            focusCurrentChapter();
        } else {
            startChapterNotificationServiceIfNeeded();
        }
    }

    @Override
    public void onSeekEnd() {
        if (getPlayer() == null) {
            return;
        }

        if (getPlayer().isControlsShown()) {
            focusCurrentChapter();
        } else {
            startChapterNotificationServiceIfNeeded();
        }
    }

    @Override
    public void onSeekPositionChanged(long positionMs) {
        if (getPlayer() != null && getPlayer().isControlsShown()) {
            updateSeekPreviewTitle(positionMs);
        }
    }

    public void onNextChapter() {
        if (getPlayer() == null) {
            return;
        }

        ChapterItem nextChapter = getNextChapter();
        getPlayer().setPositionMs(nextChapter != null ? nextChapter.getStartTimeMs() : getPlayer().getDurationMs());
        if (nextChapter != null) {
            MessageHelpers.showMessage(getContext(), nextChapter.getTitle());
        }
    }

    @Override
    public void onTickle() {
        updateLiveDescription();
    }

    private void updateLiveDescription() {
        if (getPlayer() == null || !getPlayer().isPlaying()) {
            return;
        }

        Video video = getVideo();

        if (video == null || !video.isLive || RxHelper.isAnyActionRunning(mActions)) {
            return;
        }

        loadMetadata(video, metadata -> syncCurrentVideo(metadata, video));
    }

    private void continueGroup(VideoGroup group) {
        continueGroup(group, null, true);
    }

    private void continueGroup(VideoGroup group, boolean showLoading) {
        continueGroup(group, null, showLoading);
    }

    private void continueGroup(VideoGroup group, OnVideoGroup callback, boolean showLoading) {
        if (getPlayer() == null || group == null) {
            Log.e(TAG, "Can't continue group. The group is null.");
            return;
        }

        Log.d(TAG, "continueGroup: start continue group: " + group.getTitle());

        if (showLoading) {
            getPlayer().showProgressBar(true);
        }

        MediaGroup mediaGroup = group.getMediaGroup();

        Disposable continueAction = mContentService.continueGroupObserve(mediaGroup)
                .subscribe(
                        continueMediaGroup -> {
                            getPlayer().showProgressBar(false);

                            VideoGroup videoGroup = VideoGroup.from(group, continueMediaGroup);
                            getPlayer().updateSuggestions(videoGroup);
                            mBrowseProcessor.process(videoGroup);

                            mergeUserAndRemoteQueue(videoGroup);

                            if (callback != null) {
                                callback.onVideoGroup(videoGroup);
                            } else {
                                continueGroupIfNeeded(videoGroup);
                            }
                        },
                        error -> {
                            Log.e(TAG, "continueGroup error: %s", error.getMessage());
                            if (getPlayer() != null) {
                                getPlayer().showProgressBar(false);
                            }
                        },
                        () -> {
                            if (getPlayer() != null) {
                                getPlayer().showProgressBar(false);
                            }
                        }
                );

        mActions.add(continueAction);
    }

    private void syncCurrentVideo(MediaItemMetadata mediaItemMetadata, Video video) {
        if (getPlayer() == null) {
            return;
        }

        video.sync(mediaItemMetadata);
        getPlayer().setVideo(video);

        getPlayer().setNextTitle(getNext());

        appendDislikes(video);
    }

    public void loadSuggestions(Video video) {
        if (isEmbedPlayer()) {
            return;
        }

        clearSuggestionsIfNeeded(video);
        loadMetadata(video, metadata -> updateSuggestions(metadata, video));
    }

    private void loadMetadata(Video video, OnMetadata callback) {
        disposeActions();

        if (video == null) {
            Log.e(TAG, "loadSuggestions: video is null");
            return;
        }

        Observable<MediaItemMetadata> observable;

        // NOTE: Load suggestions from mediaItem isn't robust. Because playlistId may be initialized from RemoteControlManager.
        // Video might be loaded from Channels section (has playlistParams)
        observable = mMediaItemService.getMetadataObserve(video.videoId, video.getPlaylistId(), video.playlistIndex, video.playlistParams);

        Disposable metadataAction = observable
                .subscribe(
                        callback::onMetadata,
                        error -> {
                            // Usual errors here is something with title parsing
                            String message = error.getMessage();
                            Log.e(TAG, "loadSuggestions error: %s", message);
                            if (!Helpers.containsAny(message, "fromNullable result is null")) {
                                MessageHelpers.showLongMessage(getContext(), "loadSuggestions error: %s", message);
                            }
                            error.printStackTrace();
                        }
                );

        mActions.add(metadataAction);
    }

    public Video getNext() {
        if (getPlayer() == null || getVideo() == null) {
            return null;
        }

        if (isShortsFeed()) {
            return getShort(1);
        }

        Video result = null;
        Video next = Playlist.instance().getNext();

        if (next != null) {
            next.fromQueue = true;
            result = next;
        } else if (!getVideo().isShuffled &&
                Helpers.startsWith(getVideo().getPlaylistId(), "RD") &&
                getVideo().hasNextPlaylist()) {
            result = Video.from(getVideo().nextMediaItem);
        } else if (mNextSectionVideo != null && !getVideo().isShuffled) {
            result = mNextSectionVideo;
        } else if (getVideo().nextMediaItem != null) {
            result = Video.from(getVideo().nextMediaItem);
        }

        return result;
    }

    public Video getPrevious() {
        if (getPlayer() == null || getVideo() == null) {
            return null;
        }

        if (isShortsFeed()) {
            return getShort(-1);
        }

        Video result = getPreviousFromGroup(getVideo());

        if (result == null) {
            Video previous = Playlist.instance().getPrevious();

            if (previous != null) {
                previous.fromQueue = true;
                result = previous;
            }
        }

        return result;
    }

    private Video getPreviousFromGroup(Video current) {
        Video result = null;

        if (current != null) {
            VideoGroup group = current.getGroup();

            if (group != null && !group.isEmpty()) {
                Video previous = null;

                for (Video item : group.getVideos()) {
                    if (item.equals(current)) {
                        result = previous;
                        break;
                    }

                    if (item.hasVideo() && !item.isUpcoming) {
                        previous = item;
                    }
                }
            }
        }

        return result;
    }

    /**
     * The Shorts player goes through the Shorts of the list the video is opened from, then through the Shorts feed.<br/>
     * The user queue and the playlists keep their own order.
     */
    public boolean isShortsFeed() {
        Video video = getVideo();

        return video != null && video.isShorts && !video.isRemote && !video.hasPlaylist() && !Playlist.instance().hasNext();
    }

    /**
     * The next short isn't loaded yet. Play it as soon as possible.
     */
    public void playNextShortWhenLoaded() {
        if (getPlayer() == null) {
            return;
        }

        mIsNextShortPending = true;
        getPlayer().showProgressBar(true);
        loadMoreShorts();
    }

    private Video getShort(int offset) {
        Video current = getVideo();
        int index = indexOfShort(current);

        if (index == -1) {
            clearShorts();
            VideoGroup group = current.getGroup();

            if (group != null) {
                addShorts(group);
                index = indexOfShort(current);
            }

            if (index != -1) {
                mShorts.set(index, current); // could be a clone
                mShortsGroup = group.getMediaGroup();
            } else { // opened by a link
                mShorts.clear();
                mShorts.add(current);
                index = 0;
            }
        }

        int target = index + offset;

        return target >= 0 && target < mShorts.size() ? mShorts.get(target) : null;
    }

    /**
     * Compare by the id. Other fields are changed by the metadata.
     */
    private int indexOfShort(Video video) {
        for (int i = 0; i < mShorts.size(); i++) {
            if (Helpers.equals(mShorts.get(i).videoId, video.videoId)) {
                return i;
            }
        }

        return -1;
    }

    private void addShorts(VideoGroup group) {
        for (Video item : group.getVideos()) {
            if (item.isShorts && item.hasVideo() && !item.hasPlaylist() && !item.isUpcoming && indexOfShort(item) == -1) {
                mShorts.add(item);
            }
        }
    }

    private void clearShorts() {
        RxHelper.disposeActions(mShortsAction);
        mShorts.clear();
        mShortsGroup = null;
    }

    private void loadMoreShorts() {
        if (RxHelper.isAnyActionRunning(mShortsAction)) {
            return;
        }

        boolean hasNextPage = mShortsGroup != null && mShortsGroup.getNextPageKey() != null;

        // Only the opened list is allowed for the child
        if (!hasNextPage && GeneralData.instance(getContext()).isChildModeEnabled()) {
            onShortsLoaded();
            return;
        }

        int size = mShorts.size();
        Runnable onDone = () -> {
            if (hasNextPage && mShorts.size() == size) { // the list is over, continue with the feed
                mShortsGroup = null;
                loadMoreShorts();
            } else {
                onShortsLoaded();
            }
        };

        mShortsAction = (hasNextPage ? mContentService.continueGroupObserve(mShortsGroup) : mContentService.getShortsObserve())
                .subscribe(
                        mediaGroup -> {
                            mShortsGroup = mediaGroup;
                            addShorts(VideoGroup.from(mediaGroup));
                        },
                        error -> {
                            Log.e(TAG, "loadMoreShorts error: %s", error.getMessage());
                            onDone.run();
                        },
                        onDone::run
                );
    }

    private void onShortsLoaded() {
        if (!mIsNextShortPending || getPlayer() == null) {
            return;
        }

        mIsNextShortPending = false;

        if (getNext() != null) {
            getController(VideoLoaderController.class).loadNext();
        } else {
            getPlayer().showProgressBar(false);
        }
    }

    private void clearSuggestionsIfNeeded(Video video) {
        if (video == null || getPlayer() == null) {
            return;
        }

        // Frees a lot of memory
        if (video.isRemote || !getPlayer().isSuggestionsShown()) {
            getPlayer().clearSuggestions();
        }
    }

    private void updateSuggestions(MediaItemMetadata mediaItemMetadata, Video video) {
        syncCurrentVideo(mediaItemMetadata, video);

        appendSuggestions(video, mediaItemMetadata);

        // After video suggestions
        callListener(mediaItemMetadata);
    }

    private void appendSuggestions(Video video, MediaItemMetadata mediaItemMetadata) {
        if (video == null || getPlayer() == null) {
            return;
        }

        if (!video.isRemote && getPlayer().isSuggestionsShown()) {
            Log.d(TAG, "Suggestions is opened. Seems that user want to stay here.");
            return;
        }

        getPlayer().clearSuggestions(); // clear previous videos

        appendChaptersIfNeeded(mediaItemMetadata);

        mergePlaybackAndRemoteQueueIfNeeded(video, mediaItemMetadata);

        appendSectionPlaylistIfNeeded(video);

        List<MediaGroup> suggestions = mediaItemMetadata.getSuggestions();

        if (suggestions == null) {
            String msg = "loadSuggestions: Can't obtain suggestions for video: " + video.getTitle();
            Log.e(TAG, msg);
            return;
        }

        int groupIndex = -1;
        int suggestRows = -1;

        if (GeneralData.instance(getContext()).isChildModeEnabled() || getPlayerTweaksData().isSuggestionsDisabled()) {
            suggestRows = video.hasPlaylist() ? 1 : 0;
        }

        for (MediaGroup group : suggestions) {
            groupIndex++;

            if (groupIndex == suggestRows) {
                break;
            }

            // Remove duplicated playlist
            if (groupIndex == 0 && video.isSectionPlaylistEnabled(getContext()) && video.belongsToSamePlaylistGroup()) {
                continue;
            }

            if (group != null && !group.isEmpty()) {
                VideoGroup videoGroup = VideoGroup.from(group);

                if (TextUtils.isEmpty(videoGroup.getTitle())) {
                    videoGroup.setTitle(getContext().getString(R.string.suggestions));
                    if (getPlayerTweaksData().isSuggestionsHorizontallyScrolled()) {
                        videoGroup.setId(videoGroup.getTitle().hashCode()); // merge by the id
                    }
                }

                getPlayer().updateSuggestions(videoGroup);
                mBrowseProcessor.process(videoGroup);

                if (groupIndex == 0) {
                    focusAndContinueIfNeeded(videoGroup);
                } else {
                    continueGroupIfNeeded(videoGroup);
                }
            }
        }
    }

    /**
     * Merge remote queue with player's queue (when phone cast just started or user clicked on playlist item)
     */
    private void mergePlaybackAndRemoteQueueIfNeeded(Video video, MediaItemMetadata metadata) {
        // Ensure that the user pressed video thumb on the phone
        if (video.isRemote && video.remotePlaylistId != null) {
            // Create user queue from remote queue

            List<MediaGroup> suggestions = metadata.getSuggestions();

            if (suggestions != null && !suggestions.isEmpty()) {
                MediaGroup remoteRow = suggestions.get(0);

                VideoGroup remoteGroup = VideoGroup.from(remoteRow);

                suggestions.remove(remoteRow);

                appendRemoteQueueIfNeeded(video, remoteGroup);
            }
        } else {
            appendPlaybackQueueIfNeeded();
        }
    }

    private void mergeUserAndRemoteQueue(VideoGroup videoGroup) {
        if (getPlayer() == null || getVideo() == null)
            return;

        Video video = getVideo();
        if (videoGroup.isQueue) {
            Playlist.instance().addAll(videoGroup.getVideos());
            Playlist.instance().setCurrent(video);
        }
    }

    private void appendPlaybackQueueIfNeeded() {
        if (getPlayer() == null)
            return;

        Playlist playlist = Playlist.instance();

        if (playlist.hasNext()) {
            List<Video> queue = playlist.getAllAfterCurrent();

            VideoGroup videoGroup = VideoGroup.from(queue);
            videoGroup.setTitle(getContext().getString(R.string.action_playback_queue));
            videoGroup.setId(videoGroup.getTitle().hashCode());
            videoGroup.setType(MediaGroup.TYPE_PLAYBACK_QUEUE);

            getPlayer().updateSuggestions(videoGroup);
        }
    }

    private void appendRemoteQueueIfNeeded(Video video, VideoGroup remoteGroup) {
        if (getPlayer() == null)
            return;

        remoteGroup.removeAllBefore(video);
        remoteGroup.stripPlaylistInfo(); // prefer user queue even when a phone disconnected

        if (remoteGroup.contains(video)) {
            Playlist playlist = Playlist.instance();
            playlist.removeAllAfterCurrent();
            playlist.addAll(remoteGroup.getVideos());
            playlist.setCurrent(video);
        }

        remoteGroup.setTitle(getContext().getString(R.string.action_playback_queue));
        remoteGroup.setId(remoteGroup.getTitle().hashCode());
        remoteGroup.setType(MediaGroup.TYPE_PLAYBACK_QUEUE);
        remoteGroup.isQueue = true;

        remoteGroup.setAction(VideoGroup.ACTION_REPLACE);
        getPlayer().updateSuggestions(remoteGroup);

        if (!remoteGroup.contains(video) && remoteGroup.getSize() < 100) {
            continueGroup(remoteGroup, group -> appendRemoteQueueIfNeeded(video, group), false);
        }
    }

    private void addChapterMarkersIfNeeded() {
        if (getPlayer() == null || mChapters == null) {
            return;
        }

        getPlayer().setSeekBarSegments(toSeekBarSegments(mChapters));
    }

    private void appendChapterSuggestionsIfNeeded() {
        if (getPlayer() == null || mChapters == null) {
            return;
        }

        VideoGroup videoGroup = VideoGroup.fromChapters(mChapters, getContext().getString(R.string.chapters));

        getPlayer().updateSuggestions(videoGroup);
    }

    private void startChapterNotificationServiceIfNeeded() {
        if (getPlayerTweaksData().isChapterNotificationEnabled()) {
            Utils.postDelayed(mChapterHandler, 1_000); // small delay to give a chance to complete dialog transitions
        }
    }

    private void startChapterNotificationServiceIfNeededInt() {
        if (getPlayer() == null) {
            return;
        }

        Utils.removeCallbacks(mChapterHandler);

        Pair<ChapterItem, Integer> currentChapter = getCurrentChapter();
        showChapterDialog(currentChapter != null ? currentChapter.first : null);

        if (mChapters == null) {
            return;
        }

        long positionMs = getPlayer().getPositionMs();

        ChapterItem chapter = getNextChapter();

        if (chapter != null) {
            Utils.postDelayed(mChapterHandler, (long) ((chapter.getStartTimeMs() - positionMs) * getPlayer().getSpeed()));
        }
    }

    private void appendChaptersIfNeeded(MediaItemMetadata mediaItemMetadata) {
        mChapters = mediaItemMetadata.getChapters();
        
        addChapterMarkersIfNeeded();
        appendChapterSuggestionsIfNeeded();
        startChapterNotificationServiceIfNeeded();
        focusCurrentChapter();
    }

    private void appendSectionPlaylistIfNeeded(Video video) {
        if (getPlayer() == null) {
            return;
        }

        if (!video.isSectionPlaylistEnabled(getContext()) || isShortsFeed()) {
            // Important fix. Gives priority to playlist or suggestion.
            mNextSectionVideo = null;
            return;
        }

        VideoGroup group = video.getGroup();

        if (group != null) {
            // Make the index consistent with the other sections.
            group.setPosition(-1);
            getPlayer().updateSuggestions(group);
            focusAndContinueIfNeeded(group, () -> findNextSectionVideoIfNeeded(video));
        }
    }

    private void markAsQueueIfNeeded(Video item) {
        List<Video> afterCurrent = Playlist.instance().getAllAfterCurrent();

        if (afterCurrent != null && afterCurrent.contains(item)) {
            item.fromQueue = true;
        }
    }

    private void focusCurrentChapter() {
        if (getPlayer() == null || !getPlayer().isControlsShown()) {
            return;
        }

        VideoGroup group = getPlayer().getSuggestionsByIndex(0);

        if (group == null || group.isEmpty() || !group.getVideos().get(0).isChapter) {
            return;
        }

        Pair<ChapterItem, Integer> currentChapter = getCurrentChapter();

        if (currentChapter != null) {
            getPlayer().focusSuggestedItem(currentChapter.second);
            getPlayer().setSeekPreviewTitle(currentChapter.first.getTitle());
        }
    }

    private void updateSeekPreviewTitle(long positionMs) {
        if (getPlayer() == null || !getPlayer().isControlsShown()) {
            return;
        }

        Pair<ChapterItem, Integer> currentChapter = getCurrentChapter(positionMs);

        if (currentChapter != null) {
            getPlayer().setSeekPreviewTitle(currentChapter.first.getTitle());
        }
    }

    private List<SeekBarSegment> toSeekBarSegments(List<ChapterItem> chapters) {
        if (chapters == null) {
            return null;
        }

        List<SeekBarSegment> result = new ArrayList<>();
        long markLengthMs = getPlayer().getDurationMs() / 10000;

        for (ChapterItem chapter : chapters) {
            if (chapter.getStartTimeMs() == 0) {
                continue;
            }

            SeekBarSegment seekBarSegment = new SeekBarSegment();
            float startRatio = (float) chapter.getStartTimeMs() / getPlayer().getDurationMs(); // Range: [0, 1]
            float endRatio = (float) (chapter.getStartTimeMs() + markLengthMs) / getPlayer().getDurationMs(); // Range: [0, 1]
            seekBarSegment.startProgress = startRatio;
            seekBarSegment.endProgress = endRatio;
            seekBarSegment.color = ContextCompat.getColor(getContext(), R.color.black);
            result.add(seekBarSegment);
        }

        return result;
    }

    /**
     * Most tiny ui has 8 cards in a row or 24 in grid.
     */
    private void continueGroupIfNeeded(VideoGroup group) {
        if (getPlayer() == null) {
            return;
        }

        if (MediaServiceManager.instance().shouldContinueRowGroup(getContext(), group)) {
            continueGroup(group, getPlayer().isSuggestionsShown());
        }
    }

    private void focusAndContinueIfNeeded(VideoGroup group) {
       focusAndContinueIfNeeded(group, () -> {});
    }

    private void focusAndContinueIfNeeded(VideoGroup group, Runnable onDone) {
        if (getPlayer() == null) {
            return;
        }

        Video video = getVideo();

        if (group == null || group.isEmpty() || video == null || !video.hasVideo()) {
            return;
        }

        int index = group.getVideos().indexOf(video);

        if (index >= 0) { // continuation group starts with zero index
            Log.d(TAG, "Found current video index: %s", index);
            Video found = group.getVideos().get(index);
            if (!found.isMix() || video.isSectionPlaylistEnabled(getContext())) {
                getPlayer().focusSuggestedItem(found);
            }
            mFocusCount = 0; // Stop the continuation loop
            onDone.run();
        } else if (mFocusCount > MAX_PLAYLIST_CONTINUATIONS || !video.hasPlaylist()) {
            // Stop the continuation loop. Maybe the video isn't there.
            mFocusCount = 0;
            onDone.run();
        } else {
            // load more and repeat
            continueGroup(group, newGroup -> focusAndContinueIfNeeded(newGroup, onDone), getPlayer().isSuggestionsShown());
            mFocusCount++;
        }
    }

    private void findNextSectionVideoIfNeeded(Video video) {
        //if (getPlayerData().getPlaybackMode() == PlayerConstants.PLAYBACK_MODE_SHUFFLE) {
        //    findRandomSectionVideo(video);
        //} else {
        //    findNextSectionVideo(video);
        //}

        findNextSectionVideo(video);
    }

    private void findRandomSectionVideo(Video video) {
        if (getPlayer() == null) {
            return;
        }

        mNextSectionVideo = null;

        VideoGroup group = video.getGroup();

        if (group == null || group.isEmpty()) {
            return;
        }

        int currentIdx = group.indexOf(video);

        int nextIdx = Utils.getRandomIndex(currentIdx, group.getSize());

        mNextSectionVideo = group.get(nextIdx);
        getPlayer().setNextTitle(mNextSectionVideo);
    }

    private void findNextSectionVideo(Video video) {
        if (getPlayer() == null) {
            return;
        }

        mNextSectionVideo = null;

        VideoGroup group = video.getGroup();

        if (group == null || group.isEmpty()) {
            return;
        }

        List<Video> videos = group.getVideos();
        boolean found = false;

        for (Video current : videos) {
            if (found && current.hasVideo() && !current.isUpcoming) {
                mNextRetryCount = 0;
                mNextSectionVideo = current;
                getPlayer().setNextTitle(mNextSectionVideo);
                return;
            }

            if (current.equals(video)) {
                found = true;
            }
        }

        if (mNextRetryCount > 0) {
            mNextRetryCount = 0;
        } else {
            continueGroup(group, continuation -> findNextSectionVideoIfNeeded(video), getPlayer().isSuggestionsShown());
            mNextRetryCount++;
        }
    }

    private void showChapterDialog(ChapterItem chapter) {
        AppDialogPresenter dialogPresenter = AppDialogPresenter.instance(getContext());

        if (dialogPresenter.isDialogShown() && dialogPresenter.getId() != CHAPTER_NOTIFICATION_Id) {
            // Another dialog is opened. Don't distract a user.
            return;
        }

        if (dialogPresenter.isDialogShown() && getPlayer() != null && !getPlayer().isPlaying()) {
            return;
        }

        dialogPresenter.closeDialog(); // remove previous dialog

        if (chapter == null || getPlayer() == null || getPlayer().isOverlayShown() || getPlayer().isInPIPMode() ||
                Utils.isScreenOff(getContext())) {
            return;
        }

        OptionItem acceptOption = UiOptionItem.from(
                chapter.getTitle(),
                option -> {
                    // return to previous dialog or close if no other dialogs in stack
                    dialogPresenter.closeDialog();
                    onNextChapter();
                }
        );

        dialogPresenter.appendSingleButton(acceptOption);

        dialogPresenter.enableTransparent(true);
        dialogPresenter.enableOverlay(true);
        dialogPresenter.enableExpandable(false);
        dialogPresenter.setId(CHAPTER_NOTIFICATION_Id);
        dialogPresenter.showDialog();
    }

    private ChapterItem getNextChapter() {
        if (getPlayer() == null || mChapters == null) {
            return null;
        }

        long positionMs = getPlayer().getPositionMs();
        for (ChapterItem chapter : mChapters) {
            if (chapter.getStartTimeMs() > (positionMs + 3_000)) {
                return chapter;
            }
        }

        return null;
    }

    private Pair<ChapterItem, Integer> getCurrentChapter() {
        if (getPlayer() == null || mChapters == null) {
            return null;
        }

        return getCurrentChapter(getPlayer().getPositionMs());
    }

    private Pair<ChapterItem, Integer> getCurrentChapter(long positionMs) {
        if (mChapters == null) {
            return null;
        }

        ChapterItem currentChapter = null;
        int idx = -1;

        for (ChapterItem chapter : mChapters) {
            if (chapter.getStartTimeMs() > (positionMs + 3_000)) {
                break;
            }
            currentChapter = chapter;
            idx++;
        }

        return currentChapter != null ? new Pair<>(currentChapter, idx) : null;
    }

    private void callListener(MediaItemMetadata mediaItemMetadata) {
        if (mediaItemMetadata != null) {
            getMainController().onMetadata(mediaItemMetadata);
        }
    }

    private void disposeActions() {
        RxHelper.disposeActions(mActions);
        mChapters = null;
        mNextSectionVideo = null;
        if (mBrowseProcessor != null) {
            mBrowseProcessor.dispose();
        }
    }

    private void appendDislikes(Video video) {
        if (video == null) {
            return;
        }

        if (!getPlayerTweaksData().isLikesCounterEnabled()) {
            video.likeCount = null;
            video.dislikeCount = null;
            getPlayer().setVideo(video);
            return;
        }

        Observable<DislikeData> dislikeDataObserve = mMediaItemService.getDislikeDataObserve(video.videoId);

        Disposable dislikeAction = dislikeDataObserve.subscribe(
                dislikeData -> {
                    video.sync(dislikeData);
                    getPlayer().setVideo(video);
                },
                error -> Log.e(TAG, "Dislike not working...")
        );

        mActions.add(dislikeAction);
    }
}
