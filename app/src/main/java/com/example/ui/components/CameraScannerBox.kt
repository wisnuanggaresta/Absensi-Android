package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.Account
import com.example.ui.theme.AmberGoldLight
import com.example.util.FaceRecognitionHelper
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.Executors

enum class ScannerPipelineMode {
    FACE_ONLY,
    BARCODE_ONLY,
    FACE_AND_BARCODE
}

@Composable
fun CameraScannerBox(
    mode: ScannerPipelineMode,
    enrolledCandidates: List<Account>,
    statusHint: String,
    modifier: Modifier = Modifier,
    defaultFrontCamera: Boolean = true,
    onFaceEmbeddingCaptured: (List<Float>) -> Unit = {},
    onFaceMatched: (Account, Double) -> Unit = { _, _ -> },
    onBarcodeScanned: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    var lensFacing by remember {
        mutableIntStateOf(
            if (defaultFrontCamera) CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
        )
    }
    var detectedHint by remember { mutableStateOf(statusHint) }
    var lastEventMs by remember { mutableLongStateOf(0L) }

    if (!hasCameraPermission) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .height(260.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Filled.CameraAlt,
                    contentDescription = "Izin Kamera",
                    modifier = Modifier.size(44.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Izin kamera diperlukan untuk pemindaian wajah dan barcode.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    modifier = Modifier.testTag("grant_camera_permission_button")
                ) {
                    Text("Aktifkan Kamera")
                }
            }
        }
        return
    }

    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val faceDetector = remember {
        val opts = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .build()
        FaceDetection.getClient(opts)
    }
    val barcodeScanner = remember { BarcodeScanning.getClient() }

    DisposableEffect(Unit) {
        onDispose {
            analyzerExecutor.shutdown()
            faceDetector.close()
            barcodeScanner.close()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(290.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            },
            update = { previewView ->
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                cameraProviderFuture.addListener({
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                            processCameraFrame(
                                imageProxy = imageProxy,
                                mode = mode,
                                faceDetector = faceDetector,
                                barcodeScanner = barcodeScanner,
                                enrolledCandidates = enrolledCandidates,
                                onEmbedding = { vec ->
                                    val now = System.currentTimeMillis()
                                    if (now - lastEventMs > 700L) {
                                        lastEventMs = now
                                        detectedHint = "Wajah terdeteksi dengan landmark lengkap"
                                        onFaceEmbeddingCaptured(vec)
                                    }
                                },
                                onMatched = { acc, sim ->
                                    val now = System.currentTimeMillis()
                                    if (now - lastEventMs > 2200L) {
                                        lastEventMs = now
                                        detectedHint = "Terverifikasi: ${acc.fullName} (${(sim * 100).toInt()}%)"
                                        onFaceMatched(acc, sim)
                                    }
                                },
                                onBarcode = { code ->
                                    val now = System.currentTimeMillis()
                                    if (now - lastEventMs > 2000L) {
                                        lastEventMs = now
                                        detectedHint = "Barcode terdeteksi: $code"
                                        onBarcodeScanned(code)
                                    }
                                },
                                onFaceNoMatch = {
                                    detectedHint = "Wajah terdeteksi — belum cocok dengan data terdaftar"
                                }
                            )
                        }
                        val selector = CameraSelector.Builder()
                            .requireLensFacing(lensFacing)
                            .build()
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                    } catch (e: Exception) {
                        Log.w("CameraScannerBox", "Camera bind failed: ${e.message}")
                    }
                }, ContextCompat.getMainExecutor(context))
            },
            modifier = Modifier.fillMaxSize()
        )

        // Reticle Overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val frameW = size.width * 0.62f
            val frameH = size.height * 0.68f
            val left = (size.width - frameW) / 2f
            val top = (size.height - frameH) / 2f
            drawRoundRect(
                color = AmberGoldLight.copy(alpha = 0.85f),
                topLeft = Offset(left, top),
                size = Size(frameW, frameH),
                cornerRadius = CornerRadius(28f, 28f),
                style = Stroke(width = 4f)
            )
        }

        // Top-right camera switch
        FilledTonalIconButton(
            onClick = {
                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                    CameraSelector.LENS_FACING_BACK
                } else {
                    CameraSelector.LENS_FACING_FRONT
                }
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .testTag("switch_camera_lens_button")
        ) {
            Icon(Icons.Filled.Cameraswitch, contentDescription = "Ganti Kamera")
        }

        // Bottom live detection HUD
        Surface(
            color = Color.Black.copy(alpha = 0.68f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(10.dp)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.CameraAlt,
                    contentDescription = null,
                    tint = AmberGoldLight,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = detectedHint,
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
private fun processCameraFrame(
    imageProxy: ImageProxy,
    mode: ScannerPipelineMode,
    faceDetector: com.google.mlkit.vision.face.FaceDetector,
    barcodeScanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    enrolledCandidates: List<Account>,
    onEmbedding: (List<Float>) -> Unit,
    onMatched: (Account, Double) -> Unit,
    onBarcode: (String) -> Unit,
    onFaceNoMatch: () -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage == null) {
        imageProxy.close()
        return
    }
    val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

    when (mode) {
        ScannerPipelineMode.FACE_ONLY -> {
            faceDetector.process(inputImage)
                .addOnSuccessListener { faces ->
                    val face = faces.firstOrNull()
                    if (face != null) {
                        val emb = FaceRecognitionHelper.extractEmbedding(face)
                        if (emb != null) {
                            onEmbedding(emb)
                            val match = FaceRecognitionHelper.findBestMatch(emb, enrolledCandidates)
                            if (match != null) {
                                onMatched(match.account, match.similarity)
                            } else if (enrolledCandidates.isNotEmpty()) {
                                onFaceNoMatch()
                            }
                        }
                    }
                }
                .addOnCompleteListener { imageProxy.close() }
        }

        ScannerPipelineMode.BARCODE_ONLY -> {
            barcodeScanner.process(inputImage)
                .addOnSuccessListener { barcodes ->
                    val raw = barcodes.firstOrNull()?.rawValue?.trim()
                    if (!raw.isNullOrBlank()) {
                        onBarcode(raw)
                    }
                }
                .addOnCompleteListener { imageProxy.close() }
        }

        ScannerPipelineMode.FACE_AND_BARCODE -> {
            barcodeScanner.process(inputImage)
                .addOnSuccessListener { barcodes ->
                    val raw = barcodes.firstOrNull()?.rawValue?.trim()
                    if (!raw.isNullOrBlank()) {
                        onBarcode(raw)
                    }
                }
                .addOnCompleteListener {
                    faceDetector.process(inputImage)
                        .addOnSuccessListener { faces ->
                            val face = faces.firstOrNull()
                            if (face != null) {
                                val emb = FaceRecognitionHelper.extractEmbedding(face)
                                if (emb != null) {
                                    onEmbedding(emb)
                                    val match = FaceRecognitionHelper.findBestMatch(emb, enrolledCandidates)
                                    if (match != null) {
                                        onMatched(match.account, match.similarity)
                                    }
                                }
                            }
                        }
                        .addOnCompleteListener { imageProxy.close() }
                }
        }
    }
}
