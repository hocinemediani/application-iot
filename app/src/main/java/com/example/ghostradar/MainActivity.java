package com.example.ghostradar;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;

import com.example.ghostradar.domain.ai.CaptureController.CaptureStatus;
import com.example.ghostradar.domain.config.GameConfig;
import com.example.ghostradar.domain.entity.Ghost;
import com.example.ghostradar.domain.game.GameClock;
import com.example.ghostradar.domain.game.GameInput;
import com.example.ghostradar.domain.game.GameLoop;
import com.example.ghostradar.domain.game.GameSession;
import com.example.ghostradar.domain.game.GameState;
import com.example.ghostradar.domain.game.GameWorld;
import com.example.ghostradar.domain.game.RandomSource;
import com.example.ghostradar.domain.item.BeamProfile;
import com.example.ghostradar.domain.item.EctoplasmMine;
import com.example.ghostradar.domain.sensors.SensorFrame;
import com.example.ghostradar.sensors.SensorError;
import com.example.ghostradar.sensors.SensorFrameListener;
import com.example.ghostradar.sensors.android.AndroidSensorFrameCollector;
import com.example.ghostradar.sensors.android.SensorPermissions;
import com.example.ghostradar.ui.CameraFilterStyle;
import com.example.ghostradar.ui.CameraGlitchController;
import com.example.ghostradar.ui.CaptureCombatController;
import com.example.ghostradar.ui.CaptureView;
import com.example.ghostradar.ui.FeedbackEvent;
import com.example.ghostradar.ui.GameFeedback;
import com.example.ghostradar.ui.GlitchOverlayView;
import com.example.ghostradar.ui.HudClockFormatter;
import com.example.ghostradar.ui.HudStyle;
import com.example.ghostradar.ui.MapOverlayController;
import com.example.ghostradar.ui.MapView;
import com.example.ghostradar.ui.MineAlertFormatter;
import com.example.ghostradar.ui.NoiseGaugeStyle;
import com.example.ghostradar.ui.NoiseGaugeView;
import com.example.ghostradar.ui.RecBlinkController;
import com.example.ghostradar.ui.ScreamerFeedback;
import com.example.ghostradar.ui.ScreamerOverlayController;
import com.example.ghostradar.ui.ScreamerView;
import com.google.common.util.concurrent.ListenableFuture;

import java.time.ZoneId;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "GhostRadar";

    private final SensorFrameListener frameListener = new SensorFrameListener() {
        @Override
        public void onFrame(SensorFrame frame) {
            latestFrame = frame;
            updateNoiseGauge(frame);
            if (gameLoop != null) {
                gameLoop.onFrame(frame);
                if (gameLoop.getSession().getState() == GameState.CAPTURE
                        && captureCombat == null) {
                    startCaptureIfNeeded();
                }
                updateCapture(frame);
                updateMineAlert();
                refreshMap(frame);
            }
        }

        @Override
        public void onUnavailable(SensorError error) {
            // Les indisponibilités seront affichées dans le HUD à l'étape suivante.
        }
    };

    private final GameLoop.Listener gameLoopListener = new GameLoop.Listener() {
        @Override
        public void onStateChanged(GameState previous, GameState current) {
            if (screamerController != null && current != GameState.SCREAMER) {
                screamerController.reset();
            }
            updateScreamerOverlay(current);
            if (current == GameState.CAPTURE) {
                startCaptureIfNeeded();
            } else {
                stopCaptureOverlay();
            }
            if (previous == GameState.EXPLORATION && current == GameState.TRACKING) {
                triggerSpawnGlitch();
                playFeedback(FeedbackEvent.SPAWN);
            }
            if (previous != GameState.CAPTURE && current == GameState.CAPTURE) {
                triggerCaptureGlitch();
            }
        }
    };

    private AndroidSensorFrameCollector sensorCollector;
    private SensorFrame latestFrame = SensorFrame.EMPTY;
    private GameConfig gameConfig;
    private GameLoop gameLoop;
    private GameFeedback gameFeedback;
    private PreviewView cameraPreviewView;
    private View cameraFilterOverlay;
    private GlitchOverlayView glitchOverlayView;
    private ProcessCameraProvider cameraProvider;
    private ListenableFuture<ProcessCameraProvider> cameraProviderFuture;
    private boolean cameraResumed;

    private View hudBar;
    private TextView recIndicator;
    private TextView clockText;
    private RecBlinkController recBlinkController;
    private long lastRecBlinkTickMs;
    private NoiseGaugeView noiseGaugeView;

    private ScreamerView screamerView;
    private ScreamerOverlayController screamerController;
    private ScreamerFeedback screamerFeedback;
    private OnBackPressedCallback screamerBackCallback;

    private CaptureView captureView;
    private Button captureBeamButton;
    private CaptureCombatController captureCombat;
    private long lastCaptureTickMs;

    private View mapOverlay;
    private MapView mapView;
    private TextView mapEmptyView;
    private MapOverlayController mapController;
    private OnBackPressedCallback mapBackCallback;
    private GameWorld mappedWorld;
    private TextView mineAlertBanner;
    private boolean mineStunActive;

    private final Handler hudHandler = new Handler(Looper.getMainLooper());
    private final Runnable recBlinkTick = new Runnable() {
        @Override
        public void run() {
            long now = SystemClock.uptimeMillis();
            recBlinkController.advance(now - lastRecBlinkTickMs);
            lastRecBlinkTickMs = now;
            updateRecIndicator();
            hudHandler.postDelayed(this, HudStyle.REC_BLINK_HALF_PERIOD_MS);
        }
    };
    private final Runnable clockTick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            hudHandler.postDelayed(this, HudStyle.CLOCK_REFRESH_INTERVAL_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);

        cameraPreviewView = findViewById(R.id.camera_preview);
        cameraFilterOverlay = findViewById(R.id.camera_filter_overlay);
        glitchOverlayView = findViewById(R.id.glitch_overlay);
        hudBar = findViewById(R.id.hud_bar);
        recIndicator = findViewById(R.id.hud_rec);
        clockText = findViewById(R.id.hud_clock);
        noiseGaugeView = findViewById(R.id.noise_gauge);
        screamerView = findViewById(R.id.screamer_overlay);
        recBlinkController = new RecBlinkController(HudStyle.REC_BLINK_HALF_PERIOD_MS);
        setupHudStyle();
        gameConfig = GameConfig.defaults();
        gameFeedback = new GameFeedback(this, gameConfig);
        setupNoiseGauge();
        applyCameraFilter();
        CameraGlitchController glitchController = new CameraGlitchController(
                gameConfig, RandomSource.seeded(System.nanoTime()));
        glitchOverlayView.setController(glitchController);
        gameLoop = new GameLoop(
                new GameSession(gameConfig, GameClock.system(),
                        RandomSource.seeded(System.nanoTime())),
                new GameInput(),
                gameLoopListener);
        setupMap();
        setupScreamer();
        setupCapture();
        sensorCollector = new AndroidSensorFrameCollector(this, gameConfig);
        SensorPermissions.requestIfNeeded(this);

        cameraProviderFuture = ProcessCameraProvider.getInstance(this);
        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();
                bindCameraUseCases();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                Log.e(TAG, "Initialisation CameraX interrompue", e);
            } catch (ExecutionException e) {
                Log.e(TAG, "Initialisation CameraX impossible", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void applyCameraFilter() {
        if (cameraFilterOverlay == null || gameConfig == null) {
            return;
        }
        cameraFilterOverlay.setBackgroundColor(CameraFilterStyle.argb(
                CameraFilterStyle.BLUE_IR_RGB,
                gameConfig.getCameraBlueFilterAlpha()));
    }

    private void setupHudStyle() {
        int margin = dpToPx(HudStyle.MARGIN_DP);
        ViewGroup.MarginLayoutParams params =
                (ViewGroup.MarginLayoutParams) hudBar.getLayoutParams();
        params.setMarginStart(margin);
        params.topMargin = margin;
        hudBar.setLayoutParams(params);
        hudBar.setBackgroundColor(HudStyle.BACKGROUND_ARGB);
        hudBar.setPadding(margin, margin, margin, margin);

        recIndicator.setText(HudStyle.REC_TEXT);
        recIndicator.setTextColor(HudStyle.REC_COLOR_ARGB);
        recIndicator.setTextSize(TypedValue.COMPLEX_UNIT_SP, HudStyle.TEXT_SIZE_SP);

        clockText.setTextColor(HudStyle.CLOCK_COLOR_ARGB);
        clockText.setTextSize(TypedValue.COMPLEX_UNIT_SP, HudStyle.TEXT_SIZE_SP);
        clockText.setPadding(margin, 0, 0, 0);
    }

    private void setupNoiseGauge() {
        if (noiseGaugeView == null || gameConfig == null) {
            return;
        }
        ViewGroup.MarginLayoutParams params =
                (ViewGroup.MarginLayoutParams) noiseGaugeView.getLayoutParams();
        params.setMarginEnd(dpToPx(NoiseGaugeStyle.RIGHT_MARGIN_DP));
        noiseGaugeView.setLayoutParams(params);
        noiseGaugeView.update(
                0.0,
                gameConfig.getNoiseGaugeMinDbfs(),
                gameConfig.getNoiseThresholdDbfs());
    }

    private void setupScreamer() {
        screamerController = new ScreamerOverlayController();
        screamerFeedback = new ScreamerFeedback(this, gameConfig);
        screamerBackCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                if (gameLoop == null) {
                    return;
                }
                GameState state = gameLoop.getSession().getState();
                if (screamerController.skip(gameConfig, state)) {
                    updateScreamerOverlay(state);
                }
            }
        };
        getOnBackPressedDispatcher().addCallback(this, screamerBackCallback);
    }

    private void updateScreamerOverlay(GameState state) {
        if (screamerView == null || screamerController == null || gameConfig == null) {
            return;
        }
        boolean visible = screamerController.isVisible(gameConfig, state);
        screamerView.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (screamerBackCallback != null) {
            screamerBackCallback.setEnabled(visible);
        }
        if (visible) {
            screamerView.start();
            if (screamerFeedback != null) {
                screamerFeedback.start();
            }
        } else {
            screamerView.stop();
            if (screamerFeedback != null) {
                screamerFeedback.stop();
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupCapture() {
        captureView = findViewById(R.id.capture_overlay);
        captureBeamButton = findViewById(R.id.capture_beam_button);
        if (captureBeamButton == null) {
            return;
        }
        captureBeamButton.setOnTouchListener((view, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    setCaptureBeamActive(true);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    setCaptureBeamActive(false);
                    return true;
                default:
                    return true;
            }
        });
    }

    private void setupMap() {
        mapOverlay = findViewById(R.id.map_overlay);
        mapView = findViewById(R.id.map_view);
        mapEmptyView = findViewById(R.id.map_empty);
        mineAlertBanner = findViewById(R.id.mine_alert_banner);
        mapController = new MapOverlayController();

        Button mapButton = findViewById(R.id.map_button);
        if (mapButton != null) {
            mapButton.setOnClickListener(view -> toggleMap());
        }
        Button mapCloseButton = findViewById(R.id.map_close_button);
        if (mapCloseButton != null) {
            mapCloseButton.setOnClickListener(view -> closeMap());
        }

        mapBackCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                closeMap();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, mapBackCallback);
        updateMapVisibility();
    }

    private void toggleMap() {
        if (mapController == null) {
            return;
        }
        if (mapController.isOpen()) {
            closeMap();
        } else {
            openMap();
        }
    }

    private void openMap() {
        if (mapController == null) {
            return;
        }
        mapController.open();
        updateMapVisibility();
    }

    private void closeMap() {
        if (mapController == null) {
            return;
        }
        mapController.close();
        updateMapVisibility();
    }

    private void updateMapVisibility() {
        boolean open = mapController != null && mapController.isOpen();
        if (mapOverlay != null) {
            mapOverlay.setVisibility(open ? View.VISIBLE : View.GONE);
        }
        if (mapBackCallback != null) {
            mapBackCallback.setEnabled(open);
        }
        if (open) {
            refreshMap(latestFrame);
        }
    }

    private void refreshMap(SensorFrame frame) {
        if (mapController == null || !mapController.isOpen() || mapView == null) {
            return;
        }
        GameWorld world = gameLoop == null ? null : gameLoop.getWorld();
        if (world == null) {
            mappedWorld = null;
            mapView.setVisibility(View.GONE);
            if (mapEmptyView != null) {
                mapEmptyView.setVisibility(View.VISIBLE);
            }
            return;
        }

        mapView.setVisibility(View.VISIBLE);
        if (mapEmptyView != null) {
            mapEmptyView.setVisibility(View.GONE);
        }
        if (world != mappedWorld) {
            mappedWorld = world;
            mapView.setPlayArea(world.getPlayArea());
        }
        mapView.setHauntedZones(world.getZones());
        mapView.setMines(world.getVisibleMines());
        if (frame != null && frame.hasGps()) {
            Double headingDeg = null;
            if (frame.hasCompass()) {
                headingDeg = frame.getCompass().getAzimuthDeg();
            }
            mapView.setPlayer(frame.getGps().getPosition(), headingDeg);
        } else {
            mapView.clearPlayer();
        }
    }

    private void updateMineAlert() {
        GameWorld world = gameLoop == null ? null : gameLoop.getWorld();
        Optional<EctoplasmMine.ActiveStun> stun = world == null
                ? Optional.empty()
                : world.getActiveStun();
        boolean active = stun.isPresent();
        if (active && !mineStunActive) {
            playFeedback(FeedbackEvent.MINE_STUN);
        }
        mineStunActive = active;
        if (mineAlertBanner == null) {
            return;
        }
        if (!active) {
            mineAlertBanner.setVisibility(View.GONE);
            return;
        }
        mineAlertBanner.setText(getString(R.string.mine_stun_alert,
                MineAlertFormatter.formatRemaining(stun.get().getRemainingS())));
        mineAlertBanner.setVisibility(View.VISIBLE);
    }

    private void startCaptureIfNeeded() {
        if (captureCombat != null || gameLoop == null || gameConfig == null
                || captureView == null || captureBeamButton == null) {
            return;
        }
        if (gameLoop.getSession().getState() != GameState.CAPTURE) {
            return;
        }
        GameWorld world = gameLoop.getWorld();
        if (world == null || !latestFrame.hasGps()) {
            return;
        }
        Ghost ghost = world.getGhost().orElse(null);
        if (ghost == null) {
            return;
        }

        CaptureCombatController combat = new CaptureCombatController(
                gameConfig, new BeamProfile(gameConfig),
                RandomSource.seeded(System.nanoTime()));
        if (!combat.start(latestFrame.getGps().getPosition(), ghost)) {
            return;
        }
        captureCombat = combat;
        lastCaptureTickMs = SystemClock.uptimeMillis();
        captureView.setVisibility(View.VISIBLE);
        captureView.start();
        captureBeamButton.setVisibility(View.VISIBLE);
        updateCaptureView();
    }

    private void updateCapture(SensorFrame frame) {
        if (captureCombat == null || gameLoop == null) {
            return;
        }
        if (gameLoop.getSession().getState() != GameState.CAPTURE) {
            stopCaptureOverlay();
            return;
        }
        if (gameLoop.getSession().isPaused()) {
            lastCaptureTickMs = SystemClock.uptimeMillis();
            return;
        }

        long nowMs = SystemClock.uptimeMillis();
        double deltaSeconds = Math.max(0.0, (nowMs - lastCaptureTickMs) / 1_000.0);
        lastCaptureTickMs = nowMs;
        captureCombat.update(frame.hasTilt() ? frame.getTilt() : null, deltaSeconds);
        updateCaptureView();

        if (!captureCombat.isInProgress()) {
            finishCapture(captureCombat.getStatus() == CaptureStatus.SUCCESS);
        }
    }

    private void updateCaptureView() {
        if (captureView == null || captureCombat == null) {
            return;
        }
        captureView.update(
                (float) captureCombat.getAimErrorDeg(),
                captureCombat.isLocked(),
                captureCombat.isBeamActive(),
                captureCombat.hasTilt(),
                captureCombat.getProgressS(),
                captureCombat.getRequiredSeconds(),
                (float) captureCombat.getProgressRatio(),
                captureCombat.getRemainingTimeoutS());
    }

    private void setCaptureBeamActive(boolean active) {
        if (captureCombat == null) {
            return;
        }
        captureCombat.setBeamActive(active);
        updateCaptureView();
    }

    private void finishCapture(boolean success) {
        if (gameLoop != null) {
            GameWorld world = gameLoop.getWorld();
            if (world != null) {
                if (success) {
                    world.completeCapture();
                } else {
                    world.failCapture();
                }
            }
        }
        playFeedback(success
                ? FeedbackEvent.CAPTURE_SUCCESS
                : FeedbackEvent.CAPTURE_FAILURE);
        stopCaptureOverlay();
    }

    private void stopCaptureOverlay() {
        captureCombat = null;
        if (captureBeamButton != null) {
            captureBeamButton.setPressed(false);
            captureBeamButton.setVisibility(View.GONE);
        }
        if (captureView != null) {
            captureView.stop();
            captureView.setVisibility(View.GONE);
        }
    }

    private void updateNoiseGauge(SensorFrame frame) {
        if (noiseGaugeView == null || sensorCollector == null || gameConfig == null
                || !frame.hasNoise()) {
            return;
        }
        noiseGaugeView.update(
                sensorCollector.getNoiseGaugeLevel(),
                sensorCollector.getSmoothedNoiseDbfs(),
                gameConfig.getNoiseThresholdDbfs());
    }

    private void startHud() {
        hudHandler.removeCallbacks(recBlinkTick);
        hudHandler.removeCallbacks(clockTick);
        recBlinkController.reset();
        updateRecIndicator();
        updateClock();
        lastRecBlinkTickMs = SystemClock.uptimeMillis();
        hudHandler.postDelayed(recBlinkTick, HudStyle.REC_BLINK_HALF_PERIOD_MS);
        hudHandler.postDelayed(clockTick, HudStyle.CLOCK_REFRESH_INTERVAL_MS);
    }

    private void stopHud() {
        hudHandler.removeCallbacks(recBlinkTick);
        hudHandler.removeCallbacks(clockTick);
        recBlinkController.reset();
        recIndicator.setVisibility(View.VISIBLE);
    }

    private void updateRecIndicator() {
        recIndicator.setVisibility(recBlinkController.isVisible() ? View.VISIBLE : View.INVISIBLE);
    }

    private void updateClock() {
        clockText.setText(HudClockFormatter.format(
                System.currentTimeMillis(), ZoneId.systemDefault()));
    }

    private int dpToPx(int dp) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    private void bindCameraUseCases() {
        if (!cameraResumed || cameraProvider == null || cameraPreviewView == null
                || !SensorPermissions.hasCameraPermission(this)) {
            return;
        }
        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(cameraPreviewView.getSurfaceProvider());
        try {
            cameraProvider.unbindAll();
            cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview);
        } catch (IllegalStateException | IllegalArgumentException | SecurityException e) {
            Log.w(TAG, "Caméra arrière indisponible", e);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        cameraResumed = true;
        if (gameLoop != null) {
            gameLoop.resume();
            if (gameLoop.getSession().getState() == GameState.SCREAMER) {
                updateScreamerOverlay(GameState.SCREAMER);
            }
        }
        updateMineAlert();
        refreshMap(latestFrame);
        if (sensorCollector != null) {
            sensorCollector.start(frameListener);
        }
        if (captureCombat != null && captureCombat.isInProgress()) {
            lastCaptureTickMs = SystemClock.uptimeMillis();
            if (captureView != null) {
                captureView.setVisibility(View.VISIBLE);
                captureView.start();
            }
            if (captureBeamButton != null) {
                captureBeamButton.setVisibility(View.VISIBLE);
            }
            updateCaptureView();
        }
        startHud();
        bindCameraUseCases();
    }

    @Override
    protected void onPause() {
        cameraResumed = false;
        if (gameLoop != null) {
            gameLoop.pause();
        }
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
        }
        if (sensorCollector != null) {
            sensorCollector.stop();
        }
        if (glitchOverlayView != null) {
            glitchOverlayView.cancelGlitch();
        }
        if (screamerView != null) {
            screamerView.stop();
        }
        if (screamerFeedback != null) {
            screamerFeedback.stop();
        }
        if (gameFeedback != null) {
            gameFeedback.stop();
        }
        setCaptureBeamActive(false);
        if (captureView != null) {
            captureView.stop();
        }
        if (captureBeamButton != null) {
            captureBeamButton.setPressed(false);
        }
        stopHud();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (screamerFeedback != null) {
            screamerFeedback.release();
        }
        if (gameFeedback != null) {
            gameFeedback.release();
        }
        if (captureView != null) {
            captureView.stop();
        }
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == SensorPermissions.REQUEST_CODE) {
            // cameraResumed reflète le lifecycle de l'Activity : ne pas relancer
            // les capteurs en arrière-plan si une permission arrive après onPause.
            if (sensorCollector != null && cameraResumed) {
                // Relance les capteurs dont la permission vient d'être accordée.
                sensorCollector.stop();
                sensorCollector.start(frameListener);
            }
            if (SensorPermissions.hasCameraPermission(this)) {
                bindCameraUseCases();
            }
        }
    }

    public SensorFrame getLatestFrame() {
        return latestFrame;
    }

    public GameLoop getGameLoop() {
        return gameLoop;
    }

    private void playFeedback(FeedbackEvent event) {
        if (gameFeedback != null) {
            gameFeedback.play(event);
        }
    }

    /** Hook public appelé lors de l'apparition d'un fantôme. */
    public void triggerSpawnGlitch() {
        if (glitchOverlayView != null) {
            glitchOverlayView.triggerSpawn();
        }
    }

    /** Hook public appelé lors de la capture d'un fantôme. */
    public void triggerCaptureGlitch() {
        if (glitchOverlayView != null) {
            glitchOverlayView.triggerCapture();
        }
    }
}
