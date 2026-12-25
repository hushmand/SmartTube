package com.liskovsoft.smartyoutubetv2.common.app.models.data;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class VideoShortInfoTest {
    @Test
    public void keepsOnlyChannelAndDate() {
        assertEquals("Channel \u2022 4 weeks ago", Video.createShortInfo("Channel", "Channel \u2022 583K views \u2022 4 weeks ago"));
        assertEquals("Channel \u2022 4 weeks ago", Video.createShortInfo("Channel", "4K \u2022 Channel \u2022 583K views \u2022 4 weeks ago"));
        assertEquals("Channel", Video.createShortInfo("Channel", "Channel \u2022 583K views"));
        assertEquals("Channel", Video.createShortInfo("Channel", null));
        assertEquals("Some info", Video.createShortInfo(null, "Some info"));
        assertNull(Video.createShortInfo(null, null));
    }
}
