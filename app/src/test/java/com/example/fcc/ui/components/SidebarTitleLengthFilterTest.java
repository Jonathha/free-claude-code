package com.example.fcc.ui.components;

import android.text.InputFilter;
import android.text.SpannableString;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public class SidebarTitleLengthFilterTest {
    @Test public void overflowPreservesExistingTextAndAllowsReplacement() {
        AtomicInteger warnings = new AtomicInteger();
        InputFilter filter = SidebarNativeDialog.titleLengthFilter(35, warnings::incrementAndGet);
        SpannableString full = new SpannableString("12345678901234567890123456789012345");
        assertEquals("", filter.filter("x", 0, 1, full, 35, 35).toString());
        assertEquals(1, warnings.get());
        assertNull(filter.filter("x", 0, 1, full, 0, 1));
        assertNull(filter.filter("", 0, 0, full, 0, 1));
        assertEquals(1, warnings.get());
        SpannableString shorter = new SpannableString(full.subSequence(0, 33));
        assertEquals("ab", filter.filter("abcd", 0, 4, shorter, 33, 33).toString());
        assertEquals(2, warnings.get());
        SpannableString oneLeft = new SpannableString(full.subSequence(0, 34));
        assertEquals("", filter.filter("😀", 0, 2, oneLeft, 34, 34).toString());
        assertEquals(3, warnings.get());
    }
}
