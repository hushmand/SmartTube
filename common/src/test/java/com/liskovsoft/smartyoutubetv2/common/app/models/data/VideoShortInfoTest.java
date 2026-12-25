package com.liskovsoft.smartyoutubetv2.common.app.models.data;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class VideoShortInfoTest {
    @Test
    public void keepsOnlyChannelAndDate() {
        assertEquals("Channel \u2022 4 weeks ago", shortInfo("Channel \u2022 583K views \u2022 4 weeks ago"));
        assertEquals("Channel \u2022 4 weeks ago", shortInfo("4K \u2022 Channel \u2022 583K views \u2022 4 weeks ago"));
        assertEquals("Channel", shortInfo("Channel \u2022 @handle"));
        assertEquals("Channel", shortInfo("Channel"));
        assertNull(shortInfo(null));
    }

    private static String shortInfo(String secondTitle) {
        Video video = new Video();
        video.videoId = "id";
        video.title = "Title";
        video.secondTitle = secondTitle;
        return video.getShortInfo();
    }
}
