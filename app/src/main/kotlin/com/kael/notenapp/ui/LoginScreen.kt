package com.kael.notenapp.ui

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@Composable
fun LoginScreen(viewModel: LoginViewModel, onLoggedIn: () -> Unit) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state.loggedIn, state.askClass) { if (state.loggedIn && !state.askClass) onLoggedIn() }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Untis Login", style = MaterialTheme.typography.headlineMedium)

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(selected = state.mode == LoginMode.QR, onClick = { viewModel.setMode(LoginMode.QR) }, shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)) { Text("QR") }
                SegmentedButton(selected = state.mode == LoginMode.MANUAL, onClick = { viewModel.setMode(LoginMode.MANUAL) }, shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)) { Text("Manuell") }
            }

            if (state.loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            when (state.mode) {
                LoginMode.QR -> QrMode(viewModel, state, Modifier.weight(1f))
                LoginMode.MANUAL -> ManualMode(viewModel, state)
            }

            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            if (state.askClass) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("In welche Klasse gehst du?") },
            text = {
                Column {
                    for (y in 5..13) {
                        OutlinedButton(onClick = { viewModel.confirmClass(y) }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) { Text("Jahrgang $y") }
                    }
                }
            },
            confirmButton = { }
        )
    }

    OutlinedButton(onClick = onLoggedIn) { Text("Ohne Untis weiter") }
        }
    }
}

@Composable
private fun QrMode(viewModel: LoginViewModel, state: LoginUiState, modifier: Modifier) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
    }

    if (!hasPermission) {
        Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) { Text("Kamera starten") }
    } else {
        QrCameraPreview(viewModel, state, modifier)
    }
}

private class QrAnalyzer(private val onResult: (String) -> Unit) : ImageAnalysis.Analyzer {
    private val scanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
    )
    private var frameCount = 0

    override fun analyze(image: ImageProxy) {
        frameCount++
        if (frameCount % 30 == 0) Log.d("QrScan", "frame received")
        try {
            val mediaImage = image.image
            if (mediaImage != null) {
                val inputImage = InputImage.fromMediaImage(mediaImage, image.imageInfo.rotationDegrees)
                scanner.process(inputImage)
                    .addOnSuccessListener { barcodes ->
                        for (barcode in barcodes) {
                            barcode.rawValue?.let { raw ->
                                onResult(raw)
                            }
                        }
                    }
                    .addOnCompleteListener { image.close() }
            } else {
                image.close()
            }
        } catch (e: Exception) {
            Log.d("QrScan", "Decode failed: ${e.message}")
            image.close()
        }
    }
}

@Composable
private fun QrCameraPreview(viewModel: LoginViewModel, state: LoginUiState, modifier: Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var lastDecode by remember { mutableStateOf(0L) }

    val providerFuture = remember { ProcessCameraProvider.getInstance(context) }
    val preview = remember { Preview.Builder().build() }
    val analysis = remember { ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build() }
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { providerFuture.get().unbind(preview, analysis) }
            executor.shutdown()
        }
    }

    AndroidView(
        factory = { ctx ->
            val view = PreviewView(ctx).apply { implementationMode = PreviewView.ImplementationMode.PERFORMANCE }
            preview.setSurfaceProvider(view.surfaceProvider)
            providerFuture.addListener({
                try {
                    val provider = providerFuture.get()
                    analysis.setAnalyzer(
                        executor,
                        QrAnalyzer { raw ->
                            val now = System.currentTimeMillis()
                            if (now - lastDecode > 500 && !state.loading) {
                                lastDecode = now
                                viewModel.performQrLogin(raw)
                            }
                        },
                    )
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                    Log.d("QrScan", "camera bound")
                } catch (e: Exception) {
                    Log.e("QrScan", "bind failed", e)
                }
            }, ContextCompat.getMainExecutor(ctx))
            view
        },
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun ManualMode(viewModel: LoginViewModel, state: LoginUiState) {
    var school by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }

    OutlinedTextField(value = school, onValueChange = { school = it }, label = { Text("Schule") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Benutzer") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("Passwort") },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )

    if (state.twoFaNeeded) {
        OutlinedTextField(value = token, onValueChange = { token = it }, label = { Text("2FA-Code") }, modifier = Modifier.fillMaxWidth())
    }

    Button(
        onClick = { viewModel.performManualLogin(school, user, password, token.ifBlank { null }) },
        enabled = !state.loading && school.isNotBlank() && user.isNotBlank(),
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Login") }
}