package tests;

import lib.AndroidDiagnosticSource;
import org.junit.Assert;
import org.junit.Test;

public class AndroidDiagnosticSourceUnitTests {
    @Test public void unrelatedNotificationsAreRemovedWhileAppAndPermissionDialogsRemain() {
        String xml = "<hierarchy><node package='com.android.systemui' text='Private notification'/>"
                + "<node package='com.vamapps.thecoach' text='Today'/>"
                + "<node package='com.google.android.permissioncontroller' text='Allow notifications'/></hierarchy>";
        String result = AndroidDiagnosticSource.sanitizeSystemWindows(xml);
        Assert.assertFalse(result.contains("Private notification"));
        Assert.assertTrue(result.contains("Today"));
        Assert.assertTrue(result.contains("Allow notifications"));
    }

    @Test public void theImmersiveModeBlockerRemainsWithoutOtherSystemWindowText() {
        String xml = "<hierarchy><node package='com.android.systemui' text='Private container text'>"
                + "<node package='com.android.systemui' resource-id='com.android.systemui:id/immersive_cling_title' text='Full screen'/>"
                + "<node package='com.android.systemui' resource-id='com.android.systemui:id/ok' text='Got it'/>"
                + "<node package='com.android.systemui' text='Private notification'/></node></hierarchy>";
        String result = AndroidDiagnosticSource.sanitizeSystemWindows(xml);
        Assert.assertTrue(result.contains("Full screen")); Assert.assertTrue(result.contains("Got it"));
        Assert.assertFalse(result.contains("Private"));
    }

    @Test public void malformedSourceCannotLeakItsOriginalBody() {
        String result = AndroidDiagnosticSource.sanitizeSystemWindows("<hierarchy secret='private'");
        Assert.assertFalse(result.contains("private")); Assert.assertTrue(result.contains("unavailable"));
    }
}
