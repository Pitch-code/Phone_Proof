package com.phoneproof.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.phoneproof.core.preferences.Entitlement
import com.phoneproof.core.preferences.PaidChecks
import com.phoneproof.core.preferences.SettingsRepository
import com.phoneproof.core.run.RunSession
import com.phoneproof.feature.audiotest.AudioTestRoute
import com.phoneproof.feature.buttons.VolumeButtonsRoute
import com.phoneproof.feature.cameratest.CameraTestRoute
import com.phoneproof.feature.cameratest.FlashTestRoute
import com.phoneproof.feature.charging.ChargingRoute
import com.phoneproof.feature.claims.ClaimsRoute
import com.phoneproof.feature.diagnostics.DiagnosticsRoute
import com.phoneproof.feature.emilock.EmiLockRoute
import com.phoneproof.feature.guide.GuideRoute
import com.phoneproof.feature.home.ChecksScreen
import com.phoneproof.feature.home.HomeCatalogue
import com.phoneproof.feature.home.HomeCheck
import com.phoneproof.feature.home.HomeScreen
import com.phoneproof.feature.imei.ImeiRoute
import com.phoneproof.feature.radios.RadiosRoute
import com.phoneproof.feature.reports.CompareRoute
import com.phoneproof.feature.reports.ReportDetailRoute
import com.phoneproof.feature.reports.ReportsRoute
import com.phoneproof.feature.run.RunRoute
import com.phoneproof.feature.run.RunVerdictRoute
import com.phoneproof.feature.scan.ScanRoute
import com.phoneproof.feature.screentest.ScreenTestRoute
import com.phoneproof.feature.sensortest.SensorTestRoute
import com.phoneproof.feature.settings.RedeemRoute
import com.phoneproof.feature.settings.SettingsRoute
import com.phoneproof.feature.storagespeed.StorageSpeedRoute
import com.phoneproof.feature.gpstest.GpsRoute
import com.phoneproof.feature.touchgrid.GhostTouchRoute
import com.phoneproof.feature.touchgrid.MultiTouchRoute
import com.phoneproof.feature.touchgrid.TouchWhileChargingRoute
import com.phoneproof.feature.touchgrid.TouchGridRoute
import com.phoneproof.feature.vibration.VibrationRoute

/**
 * Every destination in the app.
 *
 * `internal` rather than private so that [RunPlanRoutesTest] can assert that each step of the guided
 * run names a route that actually exists. The run stores its steps as route strings — which is what
 * lets the checklist navigate without a second lookup table to keep in sync — and the cost of that is
 * that a typo would produce a step no screen can reach. The test is what makes it safe.
 */
internal object Routes {
    const val HOME = "home"
    const val CHECKS = "checks"
    const val TOUCH = "touch"
    const val MULTI_TOUCH = "multi-touch"
    const val GHOST_TOUCH = "ghost-touch"
    const val TOUCH_WHILE_CHARGING = "touch-while-charging"
    const val GPS = "gps"
    const val LOCK = "lock"
    const val SCAN = "scan"
    const val STORAGE_SPEED = "storage-speed"
    const val DIAGNOSTICS = "diagnostics"
    const val SETTINGS = "settings"

    /**
     * Settings, arriving at the plans.
     *
     * A separate route rather than an argument on [SETTINGS] so that `launchSingleTop` still treats the
     * two as one destination while the intent stays readable at the call site.
     */
    const val SETTINGS_PLANS = "settings?focus=plans"

    /**
     * Redeeming a pass code, reached from Settings.
     *
     * Its own destination rather than a dialog inside Settings: it is the screen a buyer opens while holding
     * somebody else's phone, and it needs the whole display and a working Back rather than a sheet over a
     * list of preferences.
     */
    const val REDEEM = "redeem"
    const val REPORTS = "reports"
    const val SCREEN_PATTERNS = "screen-patterns"
    const val GUIDE = "guide"
    const val COMPARE = "compare"
    const val CLAIMS = "claims"
    const val IMEI = "imei"
    const val AUDIO = "audio"
    const val CAMERA = "camera"
    const val FLASHLIGHT = "flashlight"
    const val SENSORS = "sensors"
    const val VOLUME_BUTTONS = "volume-buttons"
    const val VIBRATION = "vibration"
    const val CHARGING = "charging"
    const val RADIOS = "radios"
    const val RUN = "run"
    const val VERDICT = "verdict"
    const val REPORT_DETAIL = "reports/{reportId}"

    fun reportDetail(id: String): String = "reports/$id"
}

/**
 * Opens a test screen, at most once on the back stack.
 *
 * Every check can be reached from three places — the checks list, the guided run's checklist, and the
 * "not tested" rows on the verdict — so without `launchSingleTop` a buyer who visits the camera test from
 * two of them ends up with two copies stacked. Back then appears not to work: it dismisses one copy and
 * lands on an identical screen, so the second press looks like the first did nothing.
 *
 * Reported from a real phone as "going back is not working properly sometimes", which is exactly what
 * duplicate destinations feel like.
 */
private fun NavHostController.navigateToCheck(route: String) {
    navigate(route) { launchSingleTop = true }
}

/**
 * Navigation wiring, and nothing else. All UI lives in feature modules so that this file never
 * becomes the place where screens quietly accumulate.
 */
@Composable
fun PhoneProofNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val context = LocalContext.current
    val settings = remember(context) { SettingsRepository(context) }

    // One session for the whole app session, held here because this is the only place composed for the
    // entire time a run is in progress — every individual test screen comes and goes.
    //
    // Deliberately not persisted. A run is one phone in one shop; reviving a half-finished one days
    // later would risk the worst bug this product could have, which is findings from one handset shown
    // against another. What survives is the saved report, which records the phone it was taken on.
    val runSession = remember { RunSession() }
    val runState by runSession.state.collectAsStateWithLifecycle()

    val entitlement by settings.effectiveEntitlement.collectAsStateWithLifecycle(Entitlement.FREE)
    val scansUsed by settings.scansUsed.collectAsStateWithLifecycle(0)

    // Every test screen below hands its findings to the session. While no run is in progress the
    // session ignores them, so a buyer opening one check from Home leaves no trace; while one is live,
    // a check opened from Home rather than from the checklist still counts, because it is the same
    // phone either way. This is the whole of the coupling: no feature module knows the run exists.
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier.fillMaxSize(),
    ) {
        composable(Routes.HOME) {
            HomeScreen(
                onStartFullTest = { navController.navigate(Routes.RUN) },
                onOpenChecks = { navController.navigate(Routes.CHECKS) },
                // The guide is no longer one of the checks: it has its own heading on Home, because
                // it is advice for the buyer's hands rather than something the phone measures.
                onOpenGuide = { navController.navigate(Routes.GUIDE) },
                onOpenReports = { navController.navigate(Routes.REPORTS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                // Lands on the plans, not the top of Settings. Someone who has just been told the trial
                // is used up should not have to hunt for what it costs.
                onOpenPlans = { navController.navigate(Routes.SETTINGS_PLANS) },
                // null for a paid tier, so no counter is shown at all rather than a limit that does
                // not apply. coerceAtLeast guards a stored count above the limit, which would
                // otherwise render as a negative number of scans left.
                freeScansLeft = if (entitlement.hasUnlimitedScans) {
                    null
                } else {
                    (Entitlement.FREE_SCAN_LIMIT - scansUsed).coerceAtLeast(0)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // The individual checks, moved off Home. Built from HomeCatalogue so the screenshot test can
        // render the same list; it used to be spelled out in both places and the test's copy fell five
        // entries behind without anything failing.
        composable(Routes.CHECKS) {
            ChecksScreen(
                checks = HomeCatalogue.map { entry ->
                    HomeCheck(
                        title = entry.title,
                        subtitle = entry.subtitle,
                        // Marked from the same source the gates read, so the marker on the row and the
                        // paywall behind it cannot disagree. `isLocked` rather than `requiresPremium`
                        // because two of these rows are gated inside their own feature module, and a
                        // buyer reading the list neither knows nor cares which one draws the paywall.
                        locked = PaidChecks.isLocked(entry.route, entitlement),
                        onClick = { navController.navigateToCheck(entry.route) },
                    )
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.CLAIMS) {
            ClaimsRoute(
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onResults = { runSession.record(Routes.CLAIMS, it) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.AUDIO) {
            AudioTestRoute(
                onResults = { runSession.record(Routes.AUDIO, it) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.CAMERA) {
            CameraTestRoute(
                onResults = { runSession.record(Routes.CAMERA, it) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Its own destination, with no permission gate: lighting the torch is a system call that needs
        // nothing, so a buyer who declined the camera can still reach this.
        composable(Routes.FLASHLIGHT) {
            FlashTestRoute(
                onResults = { runSession.record(Routes.FLASHLIGHT, it) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // No entitlement gate and no permission gate: it measures the handset in front of the buyer,
        // and Android asks for nothing to read these sensors below 200 Hz.
        composable(Routes.VOLUME_BUTTONS) {
            VolumeButtonsRoute(
                onResults = { runSession.record(Routes.VOLUME_BUTTONS, it) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.STORAGE_SPEED) {
            StorageSpeedRoute(
                onResults = { runSession.record(Routes.STORAGE_SPEED, it) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.VIBRATION) {
            PaidCheckGate(
                route = Routes.VIBRATION,
                onOpenSettings = { navController.navigate(Routes.SETTINGS_PLANS) },
                modifier = Modifier.fillMaxSize(),
            ) {
                VibrationRoute(
                    onResults = { runSession.record(Routes.VIBRATION, it) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composable(Routes.CHARGING) {
            ChargingRoute(
                onResults = { runSession.record(Routes.CHARGING, it) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.RADIOS) {
            PaidCheckGate(
                route = Routes.RADIOS,
                onOpenSettings = { navController.navigate(Routes.SETTINGS_PLANS) },
                modifier = Modifier.fillMaxSize(),
            ) {
                RadiosRoute(
                    onResults = { runSession.record(Routes.RADIOS, it) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composable(Routes.SENSORS) {
            SensorTestRoute(
                onResults = { runSession.record(Routes.SENSORS, it) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // The guided run. Step ids are these route names, which is what lets the checklist navigate
        // without a lookup table; RunPlanRoutesTest asserts every one of them resolves.
        composable(Routes.RUN) {
            RunRoute(
                session = runSession,
                onOpenStep = { route -> navController.navigateToCheck(route) },
                onSeeVerdict = { navController.navigate(Routes.VERDICT) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.VERDICT) {
            RunVerdictRoute(
                session = runSession,
                onOpenStep = { route -> navController.navigateToCheck(route) },
                onOpenReports = { navController.navigate(Routes.REPORTS) },
                // Back to Home rather than to a fresh checklist: someone who has finished with one
                // phone is usually done, and the ones who are not are standing in front of the next
                // handset and will tap the big button again anyway.
                onTestAnotherPhone = {
                    navController.popBackStack(Routes.HOME, inclusive = false)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // No entitlement gate. This is a measurement of the handset in front of the buyer rather than
        // advice or a comparison, so by the rule in monetisation.md it sits outside the paywall.
        composable(Routes.IMEI) {
            ImeiRoute(
                onResults = { runSession.record(Routes.IMEI, it) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.GUIDE) {
            GuideRoute(
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.SCREEN_PATTERNS) {
            ScreenTestRoute(
                onResults = { runSession.record(Routes.SCREEN_PATTERNS, it) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.REPORTS) {
            ReportsRoute(
                onOpenReport = { id -> navController.navigate(Routes.reportDetail(id)) },
                onCompare = { navController.navigate(Routes.COMPARE) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.COMPARE) {
            CompareRoute(modifier = Modifier.fillMaxSize())
        }

        composable(Routes.REPORT_DETAIL) { entry ->
            ReportDetailRoute(
                reportId = entry.arguments?.getString("reportId").orEmpty(),
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.TOUCH) {
            TouchGridRoute(
                onResults = { runSession.record(Routes.TOUCH, it) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.MULTI_TOUCH) {
            PaidCheckGate(
                route = Routes.MULTI_TOUCH,
                onOpenSettings = { navController.navigate(Routes.SETTINGS_PLANS) },
                modifier = Modifier.fillMaxSize(),
            ) {
                MultiTouchRoute(
                    onResults = { runSession.record(Routes.MULTI_TOUCH, it) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // No entitlement gate, deliberately. A screen that taps itself is a fault that protects the
        // buyer to know about, and monetisation.md forbids locking those — see PaidChecks. It watches
        // the handset in front of the buyer and needs no permission, so it stands beside the free checks.
        composable(Routes.GHOST_TOUCH) {
            GhostTouchRoute(
                onResults = { runSession.record(Routes.GHOST_TOUCH, it) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // A standalone check, offered on Home but not part of the guided run — the same shape as remote
        // lock. It needs a charger connected, which may not be in the room, and its watch wants an
        // undisturbed screen that would break the run's single contiguous "quiet" block if slotted in. So
        // it is reached on demand rather than folded into the checklist. No gate: a screen that taps itself
        // while charging is a fault that protects the buyer to know about, and those stay free.
        composable(Routes.TOUCH_WHILE_CHARGING) {
            TouchWhileChargingRoute(modifier = Modifier.fillMaxSize())
        }

        // A standalone Home check, not a run step: it needs the buyer outside with a clear sky and up to a
        // minute, which does not belong mid-run. It asks for location only on this screen, at the tap. Free
        // and never a fault: a blocked GPS is usually just a roof, so the check never condemns the phone.
        composable(Routes.GPS) {
            GpsRoute(modifier = Modifier.fillMaxSize())
        }

        composable(Routes.SCAN) {
            ScanRoute(
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onResults = { runSession.record(Routes.SCAN, it) },
                // During a run the run writes one report covering every step, so the scan must not
                // also write its own — on the free tier, which keeps two, that would let a single
                // run evict the previous phone from the history.
                saveOwnReport = !runState.active,
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.LOCK) {
            EmiLockRoute(modifier = Modifier.fillMaxSize())
        }

        composable(Routes.SETTINGS) {
            SettingsRoute(
                versionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE.toLong(),
                onOpenDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) },
                onOpenRedeem = { navController.navigate(Routes.REDEEM) },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // The same screen, arriving at the plans. Reached from the "tap here to see the plans" line on
        // Home, which only appears once the trial is used up — at which point being dropped at the top of
        // Settings means hunting for the thing you were just asked to buy.
        composable(Routes.SETTINGS_PLANS) {
            SettingsRoute(
                versionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE.toLong(),
                onOpenDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) },
                onOpenRedeem = { navController.navigate(Routes.REDEEM) },
                focusPlans = true,
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.REDEEM) {
            RedeemRoute(
                // Back to wherever they came from rather than to a fixed screen. Someone who redeemed a code
                // is about to start testing the phone in their hand, and the checks list they were looking
                // at is the right place to be.
                onDone = { navController.popBackStack() },
                modifier = Modifier.fillMaxSize(),
            )
        }

        composable(Routes.DIAGNOSTICS) {
            DiagnosticsRoute(
                appVersion = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE.toLong(),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
