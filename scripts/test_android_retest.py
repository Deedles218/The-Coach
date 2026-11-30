import argparse
import json
import contextlib
import io
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch, MagicMock
import run_android_retest as runner


class AndroidRetestTests(unittest.TestCase):
    def test_appium_session_scope_keeps_other_apps_and_devices_out_of_cleanup(self):
        sessions=[{'id':'own','capabilities':{'udid':'phone','appPackage':'com.vamapps.thecoach'}},
                  {'id':'other-device','capabilities':{'udid':'other','appPackage':'com.vamapps.thecoach'}},
                  {'id':'other-app','capabilities':{'udid':'phone','appPackage':'com.vamapps.thecoach.forher'}},
                  {'id':'prefixed','capabilities':{'appium:udid':'phone','appium:appPackage':'com.vamapps.thecoach'}}]
        self.assertEqual(['own','prefixed'],runner.target_sessions(sessions,'phone','com.vamapps.thecoach'))
        self.assertEqual(['own','other-app','prefixed'],runner.target_sessions(sessions,'phone'))

    def test_interruption_stops_maven_before_closing_only_its_new_session(self):
        calls=[];child=MagicMock(pid=12345)
        child.wait.side_effect=lambda **kwargs:calls.append('maven-stopped')
        args=argparse.Namespace(appium_url='http://127.0.0.1:4737/',serial='phone')
        sessions=[{'id':name,'capabilities':{'udid':'phone','appPackage':'com.vamapps.thecoach'}}for name in ['old','new']]
        def request(req,**kwargs):
            self.assertEqual('maven-stopped',calls[-1]);calls.append(req.full_url)
            self.assertEqual('DELETE',req.method);return MagicMock()
        with patch.object(runner.os,'killpg'),patch.object(runner,'appium_sessions',return_value=sessions),\
             patch.object(runner.urllib.request,'urlopen',side_effect=request):
            cleanup=runner.cleanup_interrupted_run(child,args,'com.vamapps.thecoach',{'old'})
        self.assertEqual(['maven-stopped','http://127.0.0.1:4737/session/new'],calls)
        self.assertEqual(['new'],cleanup['closedSessions']);self.assertEqual([],cleanup['errors'])

    def test_interruption_reports_unavailable_appium_instead_of_masking_the_primary_error(self):
        child=MagicMock(pid=12345);args=argparse.Namespace(appium_url='http://127.0.0.1:4737/',serial='phone')
        with patch.object(runner.os,'killpg'),patch.object(runner,'appium_sessions',side_effect=TimeoutError):
            cleanup=runner.cleanup_interrupted_run(child,args,'com.vamapps.thecoach',set())
        self.assertEqual(['Appium cleanup: TimeoutError'],cleanup['errors'])

    def test_only_otp_data_enables_the_observed_fresh_anonymous_e3_path(self):
        args=argparse.Namespace(variant='her',serial='approved-phone',android_version='13',appium_url='http://127.0.0.1:4737/',
            baseline_root=Path('/tmp'),questionnaire_reader=Path('/tmp/reader'),property=[])
        for variant in ['her','man']:
            args.variant=variant
            for test in runner.EMAIL_OTP_TESTS:
                props=runner.properties(runner.command_for({'test':test},args,{},False))
                self.assertEqual('true',props['coach.emailRelease.allowE3Preparation'])
                self.assertEqual('cross',props['coach.emailRelease.preparationDismissal'])
            for name in ['testCoa9781PurchaseLoginStartsMandatoryEmail',
                         'testCoa9782DismissOptionalRequestsWithCross',
                         'testCoa9700UpdatePreservesAnAlreadyDisplayedFirstRequest']:
                row={'test':'tests.AndroidEmailReleaseRegression#'+name}
                self.assertNotIn('coach.emailRelease.allowE3Preparation',runner.properties(runner.command_for(row,args,{},False)))
        args.variant='her';args.property=['coach.emailRelease.allowE3Preparation=false']
        self.assertEqual('false',runner.properties(runner.command_for({'test':next(iter(runner.EMAIL_OTP_TESTS))},args,{},False))['coach.emailRelease.allowE3Preparation'])

    def test_android_disclosure_uses_a_reviewed_versioned_fixture_and_allows_explicit_override(self):
        args=argparse.Namespace(variant='man',serial='approved-phone',android_version='13',appium_url='http://127.0.0.1:4737/',
            baseline_root=Path('/tmp'),questionnaire_reader=Path('/tmp/reader'),property=[])
        row={'test':'tests.OnboardingPaywallTests#test04AutoRenewalDisclosureIsExact'}
        props=runner.properties(runner.command_for(row,args,{},False))
        self.assertTrue(props['coach.paywall.expectedDisclosure'].startswith('Payment €54.99'))
        self.assertIn('Google account',props['coach.paywall.expectedDisclosure'])
        self.assertNotEqual('Subscription renews automatically. Cancel anytime. Privacy Policy & Terms of Service',
                            props['coach.paywall.expectedDisclosure'])
        args.property=['coach.paywall.expectedDisclosure=Reviewed other region']
        self.assertEqual('Reviewed other region',runner.properties(runner.command_for(row,args,{},False))['coach.paywall.expectedDisclosure'])

    def run_prepared_case(self, fail_preparation=False):
        calls=[];held=[]
        @contextlib.contextmanager
        def lease(*args,**kwargs):
            held.append(True)
            try:yield
            finally:held.pop()
        def execute(row,args,record,registry,prepare=False):
            self.assertTrue(held,'Setup and the functional case must both own the device lease')
            calls.append((row['test'],prepare))
            return {'originalTest':row['test'],'exit':1 if prepare and fail_preparation else 0}
        with tempfile.TemporaryDirectory() as tmp:
            manifest=Path(tmp)/'manifest.json';manifest.write_text('[]')
            argv=['runner','--variant','man','--serial','approved-phone','--appium-url','http://127.0.0.1:4737/',
                  '--workdir',tmp,'--output',str(Path(tmp)/'result'),'--manifest',str(manifest),
                  '--test','tests.Foo#test','--role','male-CONTENT','--prepare-first']
            registry=json.dumps({'male-CONTENT':{'variant':'male','realm':'production'}})
            with patch('sys.argv',argv),patch.object(runner,'adb',return_value='13'),\
                 patch.object(runner,'keychain',return_value=registry),patch.object(runner,'execution_lease',side_effect=lease),\
                 patch.object(runner,'execute',side_effect=execute):
                code=runner.main()
        return code,calls

    def test_preparation_and_the_case_share_one_uninterrupted_device_lease(self):
        code,calls=self.run_prepared_case()
        self.assertEqual(0,code)
        self.assertEqual([(runner.PREPARATION_TEST,True),('tests.Foo#test',False)],calls)

    def test_failed_preparation_fails_the_run_before_any_functional_case(self):
        code,calls=self.run_prepared_case(True)
        self.assertEqual(1,code);self.assertEqual([(runner.PREPARATION_TEST,True)],calls)

    def test_prepared_mode_rejects_a_test_that_would_reinstall_the_app(self):
        with tempfile.TemporaryDirectory() as tmp:
            manifest=Path(tmp)/'manifest.json';manifest.write_text('[]')
            argv=['runner','--variant','man','--serial','approved-phone','--appium-url','http://127.0.0.1:4737/',
                  '--output',str(Path(tmp)/'result'),'--manifest',str(manifest),
                  '--test','tests.MaleBuildStartScreenTests#test01MaleBuildStartScreenButtonsAndLinks',
                  '--role','male-CONTENT','--prepare-first']
            with patch('sys.argv',argv),patch.object(runner,'adb',return_value='13'),\
                 patch.object(runner,'keychain',return_value=json.dumps({'male-CONTENT':{'variant':'male','realm':'production'}})),contextlib.redirect_stderr(io.StringIO()):
                with self.assertRaises(SystemExit)as error:runner.main()
            self.assertEqual(2,error.exception.code)

    def test_fixture_preparation_restores_its_role_goal_and_saved_active_program(self):
        args=argparse.Namespace(variant='her',serial='approved-phone',android_version='13',appium_url='http://127.0.0.1:4737/',
            baseline_root=Path('/tmp'),questionnaire_reader=Path('/tmp/reader'),property=[])
        record={'onboardingGoal':'Increase pelvic sensitivity','uiBaseline':{'program':'Kegel Journey'}}
        row={'test':'tests.AndroidReleaseFixturePreparationTests#prepareAndVerifyReturningIdentity'}
        props=runner.properties(runner.command_for(row,args,record,True))
        self.assertEqual('Increase pelvic sensitivity',props['onboarding.goal'])
        self.assertEqual('Increase pelvic sensitivity',props['postAuth.questionnaire.goal'])
        self.assertEqual('Kegel Journey',props['coach.fixture.activeProgram'])
        args.property=['coach.fixture.activeProgram=Path to Desire']
        self.assertEqual('Path to Desire',runner.properties(runner.command_for(row,args,record,True))['coach.fixture.activeProgram'])

    def test_new_user_welcome_controls_start_on_a_clean_installation(self):
        for test in ['tests.CoachAuthorizationTests#testStartNowOpensQuestionnaireWithoutLogin',
                     'tests.MaleBuildStartScreenTests#test01MaleBuildStartScreenButtonsAndLinks']:
            args=argparse.Namespace(variant='man',serial='approved-phone',android_version='13',appium_url='http://127.0.0.1:4737/',
                baseline_root=Path('/tmp'),questionnaire_reader=Path('/tmp/reader'),property=[])
            props=runner.properties(runner.command_for({'test':test},args,{},False))
            self.assertEqual('false',props['android.noReset']);self.assertEqual('true',props['android.fullReset'])
            self.assertEqual(str(runner.APKS['man']),props['android.app'])

    def test_email_upgrade_fixture_uses_the_anonymous_baseline_from_the_reported_defect(self):
        for variant,version in [('man','1.44.4'),('her','2.19.4')]:
            args=argparse.Namespace(variant=variant,serial='approved-phone',android_version='13',appium_url='http://127.0.0.1:4737/',
                baseline_root=Path('/tmp'),questionnaire_reader=Path('/tmp/reader'),property=[])
            row={'test':'tests.AndroidEmailReleaseRegression#testCoa9768SupportDoesNotOverlapOtp'}
            props=runner.properties(runner.command_for(row,args,{},False))
            self.assertEqual(version,props['coach.emailRelease.previousVersion'])
            self.assertIn('app-'+version+'-',props['coach.emailRelease.previousApk'])
            self.assertNotIn('android.app',props)

    def test_full_reset_always_reinstalls_the_requested_release_artifact(self):
        args=argparse.Namespace(variant='her',serial='approved-phone',android_version='13',appium_url='http://127.0.0.1:4737/',
            baseline_root=Path('/tmp'),questionnaire_reader=Path('/tmp/reader'),property=['android.fullReset=true','android.noReset=false'])
        props=runner.properties(runner.command_for({'test':'tests.CoachAuthorizationTests#testStartNowOpensQuestionnaireWithoutLogin'},args,{},False))
        self.assertEqual(str(runner.APKS['her']),props['android.app'])
        self.assertEqual('true',props['android.fullReset'])

    def test_unpaid_masterclass_uses_the_separate_course_entitlement_fixture(self):
        row={'test':'tests.MasterclassTests#testUnpaidCourseOpensAndReturns'}
        self.assertEqual('male-MASTERCLASSFREE',runner.role_for(row,'male'))
        self.assertEqual('female-MASTERCLASSFREE',runner.role_for(row,'female'))
        self.assertEqual('male-CONTENT',runner.role_for({'test':'tests.MasterclassTests#testPurchasedAccessSurvivesReopenAndRestart'},'male'))

    def test_marketing_hero_copy_and_full_purchase_price_are_variant_specific(self):
        for variant,title in [('man','Sensual Massage'),('her','Sensual Massage for Him')]:
            args=argparse.Namespace(variant=variant,serial='approved-phone',android_version='13',appium_url='http://127.0.0.1:4737/',
                baseline_root=Path('/tmp'),questionnaire_reader=Path('/tmp/reader'),property=[])
            row={'test':'tests.MasterclassTests#testUnpaidCourseOpensAndReturns'}
            props=runner.properties(runner.command_for(row,args,{},False))
            self.assertEqual(title,props['masterclass.offerTitle'])
            self.assertEqual('$19.99 · one-time · yours to keep',props['masterclass.price'])
            self.assertEqual('UNLOCK ACCESS',props['masterclass.purchaseCta'])

    def test_single_repeat_retains_the_original_command_and_case_configuration(self):
        row={'variant':'her','test':'tests.MasterclassTests#testUnpaidCourseOpensAndReturns',
             'junit':'original/her/case/surefire-reports/TEST.xml','properties':{'masterclass.card':'Reviewed course'}}
        other=dict(row,variant='man',junit='original/man/case/surefire-reports/TEST.xml')
        self.assertIs(row,runner.row_for_test([other,row],'her',row['test']))
        self.assertEqual({'variant':'her','test':'tests.Extra#test'},runner.row_for_test([row],'her','tests.Extra#test'))

    def test_single_repeat_rejects_an_ambiguous_original_selector(self):
        row={'variant':'her','test':'tests.Foo#test'}
        with self.assertRaises(ValueError):runner.row_for_test([row,row],'her',row['test'])

    def test_case_configuration_preserves_device_binding_and_explicit_cli_precedence(self):
        args=argparse.Namespace(variant='her',serial='approved-phone',android_version='13',appium_url='http://127.0.0.1:4737/',
            baseline_root=Path('/tmp'),questionnaire_reader=Path('/tmp/reader'),property=[])
        row={'test':'tests.MasterclassTests#testNextDayRemainsLockedBeforeCompletion','properties':{
            'masterclass.webUrl':'https://reviewed.example.invalid/','android.chromedriverExecutable':'/tmp/driver',
            'android.udid':'another-device','android.appPackage':'another.application'}}
        props=runner.properties(runner.command_for(row,args,{},False))
        self.assertEqual('approved-phone',props['android.udid'])
        self.assertEqual('com.vamapps.thecoach.forher',props['android.appPackage'])
        self.assertEqual('https://reviewed.example.invalid/',props['masterclass.webUrl'])
        self.assertEqual('/tmp/driver',props['android.chromedriverExecutable'])
        args.property=['masterclass.webUrl=https://explicit.example.invalid/']
        self.assertEqual('https://explicit.example.invalid/',runner.properties(runner.command_for(row,args,{},False))['masterclass.webUrl'])

    def test_worker_snapshot_updates_changed_dependencies_before_maven(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp); worker=root/'target/android-357-retest/workers/one'
            files=['src/test/java/Screen.java','src/test/java/Base.java']
            for name in files:
                p=root/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_text('first')
            outputs=['\n'.join(files),'','base-head']
            with patch.object(runner.subprocess,'check_output',side_effect=outputs):
                before=runner.source_snapshot(worker,root)
            self.assertEqual('first',(worker/files[1]).read_text())
            (root/files[1]).write_text('changed dependency')
            with patch.object(runner.subprocess,'check_output',side_effect=outputs):
                after=runner.source_snapshot(worker,root)
            self.assertEqual('changed dependency',(worker/files[1]).read_text())
            self.assertNotEqual(before['sha256'],after['sha256'])

    def test_worker_sync_cannot_write_into_another_checkout(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp)
            with self.assertRaises(ValueError):runner.source_snapshot(root/'another-checkout',root)

    def test_skipped_missing_or_unrelated_cases_cannot_count_as_execution(self):
        test = 'tests.Foo#test'
        for cases in [[], [{'test': test, 'status': 'skipped'}],
                      [{'test': 'tests.Foo#another', 'status': 'passed'}],
                      [{'test': test, 'status': 'passed'}] * 2]:
            self.assertFalse(runner.selected_test_executed(cases, test))
        for status in ['passed', 'failure', 'error']:
            self.assertTrue(runner.selected_test_executed([{'test': test, 'status': status}], test))

    def test_manifest_partition_keeps_each_original_case_once(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);folder=root/'old/case';folder.mkdir(parents=True)
            (folder/'command.json').write_text(json.dumps(['mvn','test','-Dandroid.fullReset=true']))
            rows=[{'variant':'man','test':'tests.SmokeTests#clean','junit':'old/case/surefire-reports/TEST-tests.xml'},
                  {'variant':'man','test':'tests.ModulesTests#modules','junit':'missing/TEST-tests.xml'},
                  {'variant':'her','test':'tests.CoachProfileTests#profile','junit':'missing/TEST-tests.xml'}]
            selected=[r['test'] for lane in ['root','fresh','warm'] for r in runner.select(rows,'man',lane,root)]
            self.assertCountEqual(['tests.SmokeTests#clean','tests.ModulesTests#modules'],selected)

    def test_duplicate_selectors_are_rejected_before_running_twice(self):
        rows=[{'variant':'man','test':'tests.Foo#test','junit':'missing.xml'}]*2
        with self.assertRaises(AssertionError):runner.select(rows,'man','all',Path('/tmp'))

    def test_test_store_purchases_follow_scenarios_that_need_no_purchase(self):
        rows=[{'variant':'man','test':'tests.OnboardingPaywallTests#test01NewUserPurchasesTopSubscription'},
              {'variant':'man','test':'tests.OnboardingPaywallTests#test03TermsAndPrivacyOpens'}]
        selected=runner.select(rows,'man','all',Path('/tmp'))
        self.assertTrue(selected[0]['test'].endswith('test03TermsAndPrivacyOpens'))
        self.assertCountEqual(rows,selected)

    def test_device_and_maven_output_directory_are_exclusive(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);work=root/'worker';locks=root/'locks'
            with runner.execution_lease('device-one',work,locks):
                with self.assertRaises(BlockingIOError):
                    with runner.execution_lease('device-one',root/'another-worker',locks,blocking=False):pass
                with self.assertRaises(BlockingIOError):
                    with runner.execution_lease('device-two',work,locks,blocking=False):pass
            with runner.execution_lease('device-one',work,locks,blocking=False):pass

    def test_environment_redaction_also_protects_uid_and_jwt(self):
        text=runner.redact('qa@example.invalid 7391 uid-test eyJheader.eyJpayload.signature',
                           {'role':{'email':'qa@example.invalid','otp':'7391','uid':'uid-test'}})
        self.assertNotIn('qa@example.invalid',text);self.assertNotIn('7391',text)
        self.assertNotIn('uid-test',text);self.assertNotIn('eyJheader',text)

    def test_redaction_protects_a_new_otp_mailbox_before_it_enters_the_registry(self):
        text=runner.redact('Expected qatest12345678@example.invalid; otp=7391; versionCode=357',{})
        self.assertNotIn('qatest12345678@example.invalid',text);self.assertNotIn('7391',text)
        self.assertIn('versionCode=357',text)

    def test_dynamic_sharing_uses_the_reviewed_android_mobile_fixture(self):
        args=argparse.Namespace(variant='man',serial='approved-phone',android_version='13',appium_url='http://127.0.0.1:4737/',
            baseline_root=Path('/tmp'),questionnaire_reader=Path('/tmp/reader'),property=[])
        row={'test':'tests.MobileSharingTests#testCoa9470SharePayloadFollowsLesson'}
        fixture=runner.properties(runner.command_for(row,args,{},False))['coach.mobileCases.fixture']
        self.assertTrue(fixture.endswith('android-male-prod-1.45.7.properties'))
        self.assertIn('COA-9470.second.lesson=Clitoral System 101',Path(fixture).read_text())

    def test_localization_parameters_filter_the_existing_matrix(self):
        args=argparse.Namespace(variant='her',serial='emulator-5598',android_version='16',appium_url='http://127.0.0.1:4767/',
            baseline_root=Path('/tmp'),questionnaire_reader=Path('/tmp/reader'),property=[])
        command=runner.command_for({'test':'tests.LocalizationTests#testLocalizedScreensAndLanguagePersistence[female/fr/switch]'},args,{},False)
        props=runner.properties(command)
        self.assertEqual('fr',props['localization.locales']);self.assertEqual('switch',props['localization.scenarios'])
        self.assertEqual('tests.LocalizationTests',props['test'])
        self.assertEqual('com.vamapps.thecoach.forher',props['android.appPackage'])


if __name__=='__main__':unittest.main()
