# Java unit contracts

Run the existing device-free checks with Java 8 and the `unit-contracts` Maven
profile:

```bash
mvn -q -Punit-contracts test
```

The profile selects `*UnitTests` classes. To verify only the contracts relevant to
a change, pass their class names explicitly:

```bash
mvn -q -Punit-contracts test \
  -Dtest=tests.AndroidKegelPhaseLocatorUnitTests,tests.IOSMyProgramsScrollUnitTests,tests.TestModelScopeUnitTests
```

Surefire's `-Dtest` option overrides the profile's class selection. Use unit
classes with this profile; run mobile UI suites through their existing commands
and device/account reservations.

Each unit class runs in a separate JVM (`forkMode=always`, supported by the pinned
Surefire 2.12.4). Existing Android and iOS Page Objects assign platform locators to
shared static fields. Reusing one JVM across their unit classes can make later iOS
checks read Android selectors, depending on class loading order. Process isolation
prevents that state from crossing class boundaries. It does not change the Page
Object architecture or support mixing both native platforms within one unit class.

The profile also sets JAXP's `jdk.xml.xpathExprOpLimit` to 200 for the unit JVMs.
The default limit of 100 rejects the compound reader-practice locator before
its XML assertions can run. This bounded setting applies only to the offline
fixture evaluator; mobile driver settings, locators and assertions stay intact.
See [JAXP processing limits](https://docs.oracle.com/en/java/javase/17/security/java-api-xml-processing-jaxp-security-guide.html).

The profile preserves test assertions and reports a failure if no tests match.
Its XML reports go to `target/unit-surefire-reports`, and Allure results go to
`target/unit-allure-results`. Archive each run before reusing those directories.
Generate a unit report with the installed Allure CLI:

```bash
allure generate target/unit-allure-results -o target/unit-allure-report --clean
```

Unit results validate test logic and native contracts. Record mobile UI results
separately, with their actual device, build, account state, and artifacts.
