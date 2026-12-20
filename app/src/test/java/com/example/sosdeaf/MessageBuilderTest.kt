package com.example.sosdeaf

import com.example.sosdeaf.sms.MessageBuilder
import org.junit.Assert.assertEquals
import org.junit.Test

class MessageBuilderTest {
    @Test fun buildsLocationSms() {
        assertEquals("کمک\nhttps://maps.google.com/?q=38.9,-77.2", MessageBuilder.build(" کمک ", 38.9, -77.2))
    }

    @Test fun includesAddress() {
        assertEquals("کمک\nخانه\nhttps://maps.google.com/?q=1.0,2.0", MessageBuilder.buildWithAddress("کمک", "خانه", 1.0, 2.0))
    }
}
