package lib;

import io.qameta.allure.listener.TestLifecycleListener;
import io.qameta.allure.model.TestResult;

/** Normalizes Allure test results right before serialization for cleaner report views. */
public class AllureReadableLifecycleListener implements TestLifecycleListener {
    @Override
    public void beforeTestWrite(TestResult result) {
        AllureReportSupport.normalizeTestResult(result);
    }
}
