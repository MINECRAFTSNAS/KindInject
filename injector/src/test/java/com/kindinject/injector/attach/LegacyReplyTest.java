package com.kindinject.injector.attach;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LegacyReplyTest {
    @Test void windowsBareZeroIsSuccess() { assertTrue(AttachManager.isLegacySuccessMessage("0")); }
    @Test void unixMessageIsSuccess() { assertTrue(AttachManager.isLegacySuccessMessage("Failed to load agent library: 0")); }
    @Test void realErrorsAreNot() {
        assertFalse(AttachManager.isLegacySuccessMessage("100"));
        assertFalse(AttachManager.isLegacySuccessMessage("Failed to load agent library: 102"));
        assertFalse(AttachManager.isLegacySuccessMessage(null));
    }
}
