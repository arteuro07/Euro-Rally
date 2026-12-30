package com.eurorally.burkina.engine

import android.content.Context
import android.opengl.Matrix
import android.util.Log
import android.view.Surface
import android.view.SurfaceView
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.eurorally.burkina.data.CarPaint
import com.eurorally.burkina.data.CarSpec
import com.eurorally.burkina.data.GameCatalog
import com.google.android.filament.*
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import kotlinx.coroutines.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin

sealed interface ShowroomLoadState {
    data object Initializing : ShowroomLoadState
    data class Loading(val label: String) : ShowroomLoadState
    data class Ready(val modelName: String, val isShared: Boolean) : ShowroomLoadState
    data class Fallback(val reason: String) : ShowroomLoadState
}

/**
 * Native Google Filament PBR 3D Showroom hosting:
 * - The real warehouse_lowpoly_garage_carport.glb hangar
 * - The selected vehicle's real optimized .meshopt.glb model
 * - Live material customization (paint color, finish metallic/roughness, rim color, window tint)
 * - Strict asset disposal so only 1 car + 1 garage stay resident in GPU memory
 */
@Composable
fun FilamentShowroomHost(
    spec: CarSpec,
    paint: CarPaint,
    azimuthProvider: () -> Float,
    turntableProvider: () -> Float,
    modifier: Modifier = Modifier,
    onStateChange: (ShowroomLoadState) -> Unit
) {
    val scope = rememberCoroutineScope()
    var controller by remember { mutableStateOf<FilamentShowroomController?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            controller?.destroy()
            controller = null
        }
    }

    // Load active car GLB whenever the selected car changes
    LaunchedEffect(controller, spec.id) {
        val ctrl = controller ?: return@LaunchedEffect
        ctrl.loadCar(spec, paint)
    }

    // Apply live paint/finish/rim/tint updates without reloading geometry
    LaunchedEffect(controller, paint) {
        controller?.applyPaint(paint)
    }

    // Drive smooth 60fps Filament rendering synced to Choreographer
    LaunchedEffect(controller) {
        val ctrl = controller ?: return@LaunchedEffect
        while (isActive) {
            withFrameNanos { frameTimeNs ->
                ctrl.render(frameTimeNs, azimuthProvider(), turntableProvider())
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            SurfaceView(ctx).also { sv ->
                val ctrl = runCatching {
                    FilamentShowroomController(ctx, sv, scope, onStateChange)
                }.onFailure { err ->
                    Log.w("FilamentShowroom", "Fallback to 3D Canvas renderer", err)
                    onStateChange(ShowroomLoadState.Fallback(err.message ?: "EGL unavailable"))
                }.getOrNull()
                controller = ctrl
            }
        }
    )
}

private class FilamentShowroomController(
    private val context: Context,
    private val surfaceView: SurfaceView,
    private val scope: CoroutineScope,
    private val onStateChange: (ShowroomLoadState) -> Unit
) {
    private val engine: Engine
    private val renderer: Renderer
    private val scene: Scene
    private val view: View
    private val camera: Camera
    private val cameraEntity: Int
    private val uiHelper: UiHelper
    private val displayHelper: DisplayHelper
    private val materialProvider: UbershaderProvider
    private val assetLoader: AssetLoader
    private val resourceLoader: ResourceLoader
    private val lightEntities = mutableListOf<Int>()
    private var indirectLight: IndirectLight? = null
    private var skybox: Skybox? = null
    private var swapChain: SwapChain? = null

    private var garageAsset: FilamentAsset? = null
    private var carAsset: FilamentAsset? = null
    private var carNormTransform: NormalizedTransform? = null
    private var activeCarPath: String? = null
    private var loadJob: Job? = null
    private var isDestroyed = false

    private val workMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)
    private val finalMatrix = FloatArray(16)

    // Classified material instances for live paint/rim/tint updates
    private val bodyMaterials = mutableListOf<MaterialInstance>()
    private val rimMaterials = mutableListOf<MaterialInstance>()
    private val glassMaterials = mutableListOf<MaterialInstance>()

    init {
        Utils.init()
        onStateChange(ShowroomLoadState.Initializing)

        engine = Engine.create()
        renderer = engine.createRenderer()
        scene = engine.createScene()
        view = engine.createView()
        cameraEntity = EntityManager.get().create()
        camera = engine.createCamera(cameraEntity)

        materialProvider = UbershaderProvider(engine)
        assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
        resourceLoader = ResourceLoader(engine)

        view.scene = scene
        view.camera = camera
        view.renderQuality = view.renderQuality.apply {
            hdrColorBuffer = View.QualityLevel.MEDIUM
        }
        view.isPostProcessingEnabled = true
        view.setShadowingEnabled(true)
        view.antiAliasing = View.AntiAliasing.FXAA

        setupLightingAndAtmosphere()

        displayHelper = DisplayHelper(context)
        uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
        uiHelper.renderCallback = object : UiHelper.RendererCallback {
            override fun onNativeWindowChanged(surface: Surface) {
                swapChain?.let { engine.destroySwapChain(it) }
                swapChain = engine.createSwapChain(surface)
                displayHelper.attach(renderer, surfaceView.display)
            }

            override fun onDetachedFromSurface() {
                displayHelper.detach()
                swapChain?.let {
                    engine.destroySwapChain(it)
                    engine.flushAndWait()
                }
                swapChain = null
            }

            override fun onResized(width: Int, height: Int) {
                view.viewport = Viewport(0, 0, width, height)
                val aspect = width.toDouble() / height.coerceAtLeast(1).toDouble()
                camera.setProjection(42.0, aspect, 0.25, 120.0, Camera.Fov.VERTICAL)
            }
        }
        uiHelper.attachTo(surfaceView)

        // Load real warehouse garage carport GLB once
        scope.launch {
            loadGarageAsset()
        }
    }

    private fun setupLightingAndAtmosphere() {
        skybox = Skybox.Builder().color(0.055f, 0.075f, 0.11f, 1.0f).build(engine)
        scene.skybox = skybox

        // Synthesized 3-band SH (27 floats) warm studio + cool skylight ambient IBL
        val sh = floatArrayOf(
            0.90f, 0.86f, 0.80f, // L00
            0.18f, 0.17f, 0.20f, // L1-1
            0.34f, 0.30f, 0.24f, // L10
            -0.12f, -0.10f, -0.08f, // L11
            0.05f, 0.05f, 0.06f,
            0.04f, 0.03f, 0.02f,
            0.08f, 0.06f, 0.04f,
            -0.03f, -0.02f, -0.01f,
            0.02f, 0.02f, 0.02f
        )
        indirectLight = IndirectLight.Builder()
            .irradiance(3, sh)
            .intensity(32_000f)
            .build(engine)
        scene.indirectLight = indirectLight

        // Warm golden overhead key light (with soft shadow)
        val key = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.94f, 0.82f)
            .intensity(115_000f)
            .direction(-0.42f, -0.82f, -0.38f)
            .castShadows(true)
            .build(engine, key)
        scene.addEntity(key)
        lightEntities.add(key)

        // Cool rim fill light from opposite side for sleek silhouette highlights
        val rim = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.62f, 0.78f, 1.0f)
            .intensity(42_000f)
            .direction(0.55f, -0.45f, 0.70f)
            .castShadows(false)
            .build(engine, rim)
        scene.addEntity(rim)
        lightEntities.add(rim)

        // Warm Sahel bounce point light inside the garage carport
        val bounce = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.POINT)
            .color(1.0f, 0.80f, 0.48f)
            .intensity(280_000f)
            .position(0f, 4.8f, 0f)
            .falloff(22f)
            .build(engine, bounce)
        scene.addEntity(bounce)
        lightEntities.add(bounce)
    }

    private suspend fun readGlbBuffer(assetPath: String): ByteBuffer? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = context.assets.open(assetPath).use { it.readBytes() }
            if (!ModelNormalization.isValidGlbHeader(bytes)) return@runCatching null
            ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply {
                put(bytes)
                rewind()
            }
        }.onFailure { err ->
            Log.e("FilamentShowroom", "Failed reading GLB asset $assetPath", err)
        }.getOrNull()
    }

    private suspend fun loadGarageAsset() {
        val buf = readGlbBuffer(GameCatalog.SHOWROOM_GLB_ASSET) ?: return
        if (isDestroyed) return
        val asset = runCatching { assetLoader.createAsset(buf) }.getOrNull() ?: return
        runCatching {
            resourceLoader.loadResources(asset)
            resourceLoader.evictResourceData()
            asset.releaseSourceData()
        }.onFailure {
            assetLoader.destroyAsset(asset)
            return
        }

        val bb = asset.boundingBox
        val norm = ModelNormalization.computeShowroomTransform(
            bb.center[0], bb.center[1], bb.center[2],
            bb.halfExtent[0], bb.halfExtent[1], bb.halfExtent[2],
            targetSpanMeters = 26f
        )
        Matrix.setIdentityM(workMatrix, 0)
        Matrix.translateM(workMatrix, 0, norm.translateX, norm.translateY, norm.translateZ)
        Matrix.scaleM(workMatrix, 0, norm.scale, norm.scale, norm.scale)

        val tm = engine.transformManager
        tm.setTransform(tm.getInstance(asset.root), workMatrix)
        scene.addEntities(asset.entities)
        garageAsset = asset
    }

    fun loadCar(spec: CarSpec, initialPaint: CarPaint) {
        if (isDestroyed) return
        val path = spec.glbAssetPath
        if (path.isBlank()) {
            onStateChange(ShowroomLoadState.Fallback("Modèle GLB non défini"))
            return
        }
        // If same GLB mesh is already active (e.g. shared chassis alias), just re-apply paint/scale
        if (path == activeCarPath && carAsset != null) {
            updateNormalizedCarBounds(carAsset!!, spec)
            applyPaint(initialPaint)
            onStateChange(ShowroomLoadState.Ready(spec.name, spec.isSharedChassis))
            return
        }

        loadJob?.cancel()
        loadJob = scope.launch {
            onStateChange(ShowroomLoadState.Loading(spec.name))
            val buf = readGlbBuffer(path)
            if (isDestroyed) return@launch
            if (buf == null) {
                onStateChange(ShowroomLoadState.Fallback("Asset manquant : $path"))
                return@launch
            }

            // Strictly dispose previous car asset BEFORE attaching the new one (memory safety)
            disposeCarAsset()

            val asset = runCatching { assetLoader.createAsset(buf) }.getOrNull()
            if (asset == null) {
                onStateChange(ShowroomLoadState.Fallback("Échec décodage GLB"))
                return@launch
            }
            val loadedOk = runCatching {
                resourceLoader.loadResources(asset)
                resourceLoader.evictResourceData()
                asset.releaseSourceData()
                true
            }.getOrDefault(false)

            if (!loadedOk) {
                assetLoader.destroyAsset(asset)
                onStateChange(ShowroomLoadState.Fallback("Échec chargement textures"))
                return@launch
            }

            carAsset = asset
            activeCarPath = path
            updateNormalizedCarBounds(asset, spec)
            indexCarMaterials(asset)
            applyPaint(initialPaint)
            scene.addEntities(asset.entities)
            onStateChange(ShowroomLoadState.Ready(spec.name, spec.isSharedChassis))
        }
    }

    private fun updateNormalizedCarBounds(asset: FilamentAsset, spec: CarSpec) {
        val bb = asset.boundingBox
        carNormTransform = ModelNormalization.computeCarTransform(
            centerX = bb.center[0],
            centerY = bb.center[1],
            centerZ = bb.center[2],
            halfExtentX = bb.halfExtent[0],
            halfExtentY = bb.halfExtent[1],
            halfExtentZ = bb.halfExtent[2],
            targetLengthMeters = spec.modelLengthMeters,
            extraYawOffsetDeg = spec.modelYawOffsetDeg
        )
    }

    private fun indexCarMaterials(asset: FilamentAsset) {
        bodyMaterials.clear()
        rimMaterials.clear()
        glassMaterials.clear()
        val rm = engine.renderableManager
        for (entity in asset.entities) {
            if (!rm.hasComponent(entity)) continue
            val ri = rm.getInstance(entity)
            val count = rm.getPrimitiveCount(ri)
            for (i in 0 until count) {
                val mi = rm.getMaterialInstanceAt(ri, i)
                when (ModelNormalization.classifyMaterial(mi.name)) {
                    MaterialRole.BODY_PAINT -> bodyMaterials.add(mi)
                    MaterialRole.RIM -> rimMaterials.add(mi)
                    MaterialRole.GLASS -> glassMaterials.add(mi)
                    MaterialRole.PRESERVE -> Unit
                }
            }
        }
    }

    fun applyPaint(paint: CarPaint) {
        if (isDestroyed || carAsset == null) return
        val bodyRgb = ModelNormalization.hexToRgb(paint.color, 0xD9A83F)
        val rimRgb = ModelNormalization.hexToRgb(paint.rimColor, 0xB8BDC4)
        val glassRgb = ModelNormalization.hexToRgb(paint.tint, 0x263744)

        val (metallic, roughness) = when (paint.finish) {
            "matte" -> 0.12f to 0.78f
            "vivid" -> 0.35f to 0.16f
            else -> 0.78f to 0.24f // metal
        }

        for (mi in bodyMaterials) {
            if (mi.material.hasParameter("baseColorFactor")) {
                mi.setParameter("baseColorFactor", Colors.RgbaType.SRGB, bodyRgb[0], bodyRgb[1], bodyRgb[2], 1.0f)
            }
            if (mi.material.hasParameter("metallicFactor")) {
                mi.setParameter("metallicFactor", metallic)
            }
            if (mi.material.hasParameter("roughnessFactor")) {
                mi.setParameter("roughnessFactor", roughness)
            }
        }
        for (mi in rimMaterials) {
            if (mi.material.hasParameter("baseColorFactor")) {
                mi.setParameter("baseColorFactor", Colors.RgbaType.SRGB, rimRgb[0], rimRgb[1], rimRgb[2], 1.0f)
            }
            if (mi.material.hasParameter("metallicFactor")) {
                mi.setParameter("metallicFactor", 0.85f)
            }
            if (mi.material.hasParameter("roughnessFactor")) {
                mi.setParameter("roughnessFactor", 0.22f)
            }
        }
        for (mi in glassMaterials) {
            if (mi.material.hasParameter("baseColorFactor")) {
                mi.setParameter("baseColorFactor", Colors.RgbaType.SRGB, glassRgb[0], glassRgb[1], glassRgb[2], 0.62f)
            }
        }
    }

    private fun disposeCarAsset() {
        carAsset?.let { asset ->
            scene.removeEntities(asset.entities)
            assetLoader.destroyAsset(asset)
        }
        carAsset = null
        activeCarPath = null
        bodyMaterials.clear()
        rimMaterials.clear()
        glassMaterials.clear()
    }

    fun render(frameTimeNs: Long, azimuth: Float, turntableRotation: Float) {
        if (isDestroyed) return
        val sc = swapChain ?: return
        if (!uiHelper.isReadyToRender) return

        // Update car turntable rotation with preserved grounding & normalization
        val asset = carAsset
        val norm = carNormTransform
        if (asset != null && norm != null) {
            Matrix.setIdentityM(workMatrix, 0)
            val totalYawDeg = (turntableRotation * (180f / Math.PI.toFloat())) + norm.autoAlignYawDeg
            Matrix.rotateM(workMatrix, 0, totalYawDeg, 0f, 1f, 0f)
            Matrix.setIdentityM(tempMatrix, 0)
            Matrix.translateM(tempMatrix, 0, norm.translateX, norm.translateY, norm.translateZ)
            Matrix.scaleM(tempMatrix, 0, norm.scale, norm.scale, norm.scale)
            Matrix.multiplyMM(finalMatrix, 0, workMatrix, 0, tempMatrix, 0)
            val tm = engine.transformManager
            tm.setTransform(tm.getInstance(asset.root), finalMatrix)
        }

        // Orbit camera smoothly around the showroom car
        val camDist = 6.2
        val camX = sin(azimuth.toDouble()) * camDist
        val camZ = cos(azimuth.toDouble()) * camDist
        camera.lookAt(
            camX, 1.85, camZ,
            0.0, 0.72, 0.0,
            0.0, 1.0, 0.0
        )

        if (renderer.beginFrame(sc, frameTimeNs)) {
            renderer.render(view)
            renderer.endFrame()
        }
    }

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        loadJob?.cancel()
        uiHelper.detach()
        displayHelper.detach()

        disposeCarAsset()
        garageAsset?.let { asset ->
            scene.removeEntities(asset.entities)
            assetLoader.destroyAsset(asset)
        }
        garageAsset = null

        for (le in lightEntities) {
            scene.removeEntity(le)
            engine.destroyEntity(le)
            EntityManager.get().destroy(le)
        }
        lightEntities.clear()

        indirectLight?.let { engine.destroyIndirectLight(it) }
        skybox?.let { engine.destroySkybox(it) }
        swapChain?.let { engine.destroySwapChain(it) }

        resourceLoader.destroy()
        assetLoader.destroy()
        materialProvider.destroyMaterials()
        materialProvider.destroy()

        engine.destroyRenderer(renderer)
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroy()
    }
}
