package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bluetooth.P7Protocol
import com.example.data.MeasurementEntity
import com.example.model.NutrientModel
import com.example.viewmodel.BLEDevice
import com.example.viewmodel.ConnectionStatus
import com.example.viewmodel.SpectrometerViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CottonSpecTheme {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    containerColor = Color(0xFFF8FAF6) // Professional Polish: pale organic background
                ) { innerPadding ->
                    MainScreen(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun CottonSpecTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF386A20),      // Leaf Green (M3 core)
            onPrimary = Color.White,
            secondary = Color(0xFF5D6257),    // Slate secondary
            onSecondary = Color.White,
            tertiary = Color(0xFFF5E296),     // Soft gold
            background = Color(0xFFF8FAF6),   // Clean Pale Olive Base
            surface = Color.White,
            surfaceVariant = Color(0xFFE1E3DE) // Muted container background
        ),
        content = content
    )
}

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    viewModel: SpectrometerViewModel = viewModel()
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("棉花养分监测", "高光谱方程参数", "历史分析记录")

    // Collect variables from ViewModel
    val connectionStatus by viewModel.connectionStatus.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val historyList by viewModel.historyList.collectAsState()

    // Location & BLE Permissions request launcher
    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissionsResult ->
        val allGranted = permissionsResult.values.all { it }
        if (allGranted) {
            Toast.makeText(context, "蓝牙模块授权成功！", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "注意：真机蓝牙物理扫描功能需要开启GPS且授予定位权限。", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions.add(Manifest.permission.BLUETOOTH_SCAN)
            permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
            permissions.add(Manifest.permission.ACCESS_FINE_LOCATION)
            permissions.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        } else {
            permissions.add(Manifest.permission.BLUETOOTH)
            permissions.add(Manifest.permission.BLUETOOTH_ADMIN)
            permissions.add(Manifest.permission.ACCESS_FINE_LOCATION)
            permissions.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        val neededPermissions = permissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }

        if (neededPermissions.isNotEmpty()) {
            permissionsLauncher.launch(neededPermissions.toTypedArray())
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // App Main Header
        LogoHeaderSection()

        // Material 3 Primary Scrollable / Fixed Tab Row
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth()
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    modifier = Modifier.testTag("tab_button_$index"),
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 14.sp
                        )
                    }
                )
            }
        }

        // Status bar ticker
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFFD7E8CD), // Professional Polish light green banner
            tonalElevation = 1.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when (connectionStatus) {
                        ConnectionStatus.CONNECTED -> Icons.Default.BluetoothConnected
                        ConnectionStatus.SCANNING -> Icons.Default.Search
                        else -> Icons.Default.BluetoothDisabled
                    },
                    contentDescription = "Status Icon",
                    tint = Color(0xFF101F0A),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = statusMessage,
                    fontSize = 12.sp,
                    color = Color(0xFF101F0A),
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        HorizontalDivider(color = Color(0xFFC2C9BD))

        // Main Pages Render
        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
        ) {
            when (selectedTab) {
                0 -> NutrientAnalysisTab(viewModel = viewModel)
                1 -> EquationModelTab(viewModel = viewModel)
                2 -> HistoryTab(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun LogoHeaderSection() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Cotton bud stylized brand icon
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Color(0xFF386A20), CircleShape) // Professional Polish Green
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Eco,
                    contentDescription = "Cotton Brand Logo",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "绵绵丰",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = Color(0xFF191C19) // Professional Polish text color
                )
                Text(
                    text = "棉花高光谱无损养分检测仪",
                    fontSize = 11.sp,
                    color = Color(0xFF386A20) // Professional Polish Green accent
                )
            }
        }

        // Standard UTC clock/time reference representation
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(24.dp), // Softer layout
            border = BorderStroke(1.dp, Color(0xFFC2C9BD)) // Neutral outline
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = "Time",
                    tint = Color(0xFF386A20),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "光谱校验就绪",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF386A20)
                )
            }
        }
    }
}

@Composable
fun NutrientAnalysisTab(viewModel: SpectrometerViewModel) {
    val scrollState = rememberScrollState()

    val connectionStatus by viewModel.connectionStatus.collectAsState()
    val scannedDevices by viewModel.scannedDevices.collectAsState()
    val deviceInfo by viewModel.deviceInfo.collectAsState()
    val handshakeCompleted by viewModel.handshakeCompleted.collectAsState()

    val whiteboardData by viewModel.whiteboardData.collectAsState()
    val darkCurrentData by viewModel.darkCurrentData.collectAsState()
    val sampleRawData by viewModel.sampleRawData.collectAsState()
    val reflectanceData by viewModel.reflectanceData.collectAsState()
    val estimationResult by viewModel.estimationResult.collectAsState()

    // Screen state variables
    var showDeviceDialog by remember { mutableStateOf(false) }
    var sampleModeName by remember { mutableStateOf("健康棉花") }
    var inputTitle by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Banner Hero Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.LightGray)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_cotton_banner),
                contentDescription = "Cotton Banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Overlay gradient
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))
                        )
                    )
            )
            Text(
                text = "科学种植 • 高精无损测土配方",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp)
            )
        }

        // Bluetooth Setup Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color(0xFFC2C9BD))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Bluetooth,
                            contentDescription = "Bluetooth Connect",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "光谱物理连接",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = Color(0xFF191C19)
                        )
                    }


                }

                Spacer(modifier = Modifier.height(8.dp))

                if (connectionStatus == ConnectionStatus.DISCONNECTED) {
                    Button(
                        onClick = {
                            showDeviceDialog = true
                            viewModel.startScan()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("scan_connect_button"),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("扫描并连接光谱仪", fontWeight = FontWeight.Bold)
                    }
                } else if (connectionStatus == ConnectionStatus.CONNECTING || connectionStatus == ConnectionStatus.SCANNING) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = "通道对接中，请稍候...", fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                } else {
                    // Connected Status Dashboard
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFD7E8CD), RoundedCornerShape(16.dp))
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "在线型号: ${deviceInfo?.model ?: "P7-Spectral"}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF101F0A)
                            )
                            Text(
                                text = "固件: v${deviceInfo?.mcuVersion ?: "1.0.0"}",
                                fontSize = 11.sp,
                                color = Color(0xFF101F0A).copy(alpha = 0.8f)
                            )
                        }
                        Text(
                            text = "出厂序列号: ${deviceInfo?.serialNum ?: "未知"}",
                            fontSize = 11.sp,
                            color = Color(0xFF101F0A).copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.disconnect() },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFBA1A1A)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .testTag("disconnect_button"),
                            shape = RoundedCornerShape(19.dp)
                        ) {
                            Text("安全断开光谱仪设备", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Spectrometer Core Calibration Progress Card
        if (connectionStatus == ConnectionStatus.CONNECTED) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0xFFC2C9BD))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "步骤 1: 精准定标校验",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "反射率解算前，必须定标基准环境，消除仪器噪点。",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Whiteboard card
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { viewModel.runWhiteboardCalibration() }
                                .testTag("calibrate_whiteboard_card"),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (whiteboardData != null) Color(0xFFD7E8CD) else Color(0xFFF8FAF6)
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (whiteboardData != null) Color(0xFF386A20) else Color(0xFFC2C9BD)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = if (whiteboardData != null) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = "Whiteboard",
                                    tint = if (whiteboardData != null) Color(0xFF386A20) else Color.Gray,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "白板自动定标", 
                                    fontSize = 13.sp, 
                                    fontWeight = FontWeight.Bold,
                                    color = if (whiteboardData != null) Color(0xFF101F0A) else Color(0xFF191C19)
                                )
                                Text(
                                    text = if (whiteboardData != null) "已锁存(18通道)" else "未采集(开灯)",
                                    fontSize = 10.sp,
                                    color = Color.Gray
                                )
                            }
                        }

                        // Dark current card
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { viewModel.runDarkCurrentCalibration() }
                                .testTag("calibrate_dark_card"),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (darkCurrentData != null) Color(0xFFD7E8CD) else Color(0xFFF8FAF6)
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (darkCurrentData != null) Color(0xFF386A20) else Color(0xFFC2C9BD)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = if (darkCurrentData != null) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = "Dark Current",
                                    tint = if (darkCurrentData != null) Color(0xFF386A20) else Color.Gray,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "黑影暗电流采集", 
                                    fontSize = 13.sp, 
                                    fontWeight = FontWeight.Bold,
                                    color = if (darkCurrentData != null) Color(0xFF101F0A) else Color(0xFF191C19)
                                )
                                Text(
                                    text = if (darkCurrentData != null) "已排除底噪" else "未采集(关灯)",
                                    fontSize = 10.sp,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                }
            }

            // Measurement & Sampling Action
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0xFFC2C9BD))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "步骤 2: 棉花活体高光谱测量",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Text(text = "棉叶样本生理特征分组 (便于养分对照)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF191C19))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("健康棉花", "严重缺氮", "富氮偏高").forEach { mode ->
                            FilterChip(
                                selected = sampleModeName == mode,
                                onClick = { sampleModeName = mode },
                                label = { Text(mode, fontSize = 12.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = { viewModel.measureCottonSample(sampleModeName) },
                        enabled = whiteboardData != null && darkCurrentData != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("run_measure_button"),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Measure")
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("开始棉花探头光谱采样", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (whiteboardData == null || darkCurrentData == null) {
                        Text(
                            text = "⚠ 请先完成第1步的白板和黑影定标校准",
                            color = Color(0xFFBA1A1A),
                            fontSize = 11.sp,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }
        }

        // Spectral results display
        if (estimationResult != null && reflectanceData != null) {
            // NPK Result Panel
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0xFFC2C9BD))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "实时养分测算结果",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color(0xFF191C19)
                    )
                    Text(
                        text = "基于18波段高反射率载入多元模型估算：",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // 3 columns for N, P, K
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NutrientItemGauge(
                            label = "氮 (N) 含量",
                            value = estimationResult?.nitrogen ?: 0.0,
                            unit = "%",
                            status = estimationResult?.nitrogenStatus ?: NutrientModel.NutrientStatus.OPTIMAL,
                            modifier = Modifier.weight(1f)
                        )
                        NutrientItemGauge(
                            label = "有效磷 (P)",
                            value = estimationResult?.phosphorus ?: 0.0,
                            unit = "%",
                            status = estimationResult?.phosphorusStatus ?: NutrientModel.NutrientStatus.OPTIMAL,
                            modifier = Modifier.weight(1f)
                        )
                        NutrientItemGauge(
                            label = "速效钾 (K)",
                            value = estimationResult?.potassium ?: 0.0,
                            unit = "%",
                            status = estimationResult?.potassiumStatus ?: NutrientModel.NutrientStatus.OPTIMAL,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Agronomical recommendation
                    Text(
                        text = "🌱 农情诊断及施肥建议：",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFF386A20)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF8FAF6), RoundedCornerShape(16.dp))
                            .border(BorderStroke(1.dp, Color(0xFFC2C9BD)), RoundedCornerShape(16.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = estimationResult?.recommendation ?: "",
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = Color(0xFF191C19)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Save Section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputTitle,
                            onValueChange = { inputTitle = it },
                            placeholder = { Text("输入样本名称 (e.g., 东区棉田-5)", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("save_title_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF386A20),
                                unfocusedBorderColor = Color(0xFFC2C9BD),
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                viewModel.saveCurrentMeasurement(inputTitle)
                                inputTitle = ""
                            },
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("save_measurement_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("归档入库", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Reflectance Spectroscopy Visualizer
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0xFFC2C9BD))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "18波段光谱反射特性曲线",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color(0xFF386A20)
                    )
                    Text(
                        text = "根据公式由(样品数据+暗电流)/(白板数据-暗电流)算出各波段反射率(%)",
                        fontSize = 10.sp,
                        color = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Canvas spectral layout
                    val mapData = reflectanceData ?: emptyMap()
                    ReflectanceChart(mapData = mapData)

                    Spacer(modifier = Modifier.height(12.dp))

                    // Expandable list details of all Wavelengths
                    var showFullMatrix by remember { mutableStateOf(false) }

                    OutlinedButton(
                        onClick = { showFullMatrix = !showFullMatrix },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                    ) {
                        Text(if (showFullMatrix) "折叠各波段绝对反射数值" else "查看18波段绝对反射率明细 Table")
                    }

                    if (showFullMatrix) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF8FAF6), RoundedCornerShape(16.dp))
                                .border(BorderStroke(1.dp, Color(0xFFC2C9BD)), RoundedCornerShape(16.dp))
                                .padding(12.dp)
                        ) {
                            P7Protocol.WAVELENGTHS.chunked(3).forEach { rowWavelengths ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowWavelengths.forEach { wl ->
                                        val pct = (mapData[wl] ?: 0.0) * 100.0
                                        Card(
                                            modifier = Modifier.weight(1f),
                                            colors = CardDefaults.cardColors(containerColor = Color.White),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(0.5.dp, Color(0xFFC2C9BD))
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(text = "${wl}nm", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF191C19))
                                                Text(
                                                    text = String.format(Locale.US, "%.1f%%", pct),
                                                    fontSize = 11.sp,
                                                    color = Color(0xFF386A20),
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Empty State analysis helper
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0xFFC2C9BD))
            ) {
                Column(
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = "Analysis Placeholder",
                        tint = Color(0xFFC2C9BD),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "数据待采集",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = Color(0xFF191C19)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "请于上方连接光谱仪探头，并依次进行白板定标、暗电流定标后开始棉叶无损估算。",
                        fontSize = 12.sp,
                        color = Color.Gray,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }

    // Bluetooth Devices Scanning Popup Drawer
    if (showDeviceDialog) {
        AlertDialog(
            onDismissRequest = {
                showDeviceDialog = false
                if (connectionStatus == ConnectionStatus.SCANNING) {
                    viewModel.disconnect()
                }
            },
            title = { Text("配对高光谱监测端 (P7_link)", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(text = "系统正在搜寻光谱仪BLE发射频段：", fontSize = 12.sp, color = Color.Gray)
                    Spacer(modifier = Modifier.height(10.dp))

                    if (scannedDevices.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("信号嗅探中...", fontSize = 12.sp)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.heightIn(max = 200.dp)
                        ) {
                            items(scannedDevices) { dev ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.connectDevice(dev)
                                            showDeviceDialog = false
                                        }
                                        .testTag("device_list_item_${dev.address}"),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F8E9)),
                                    border = BorderStroke(1.dp, Color(0xFFDCEDC8))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(text = dev.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text(text = dev.address, fontSize = 10.sp, color = Color.Gray)
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.SignalCellularAlt,
                                                contentDescription = "Signal",
                                                modifier = Modifier.size(16.dp),
                                                tint = Color(0xFF689F38)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(text = "${dev.rssi}dBm", fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(
                        onClick = {
                            viewModel.startScan()
                        }
                    ) {
                        Text("重新扫描")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(
                        onClick = {
                            showDeviceDialog = false
                            viewModel.disconnect()
                        }
                    ) {
                        Text("取消")
                    }
                }
            }
        )
    }
}

@Composable
fun NutrientItemGauge(
    label: String,
    value: Double,
    unit: String,
    status: NutrientModel.NutrientStatus,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(android.graphics.Color.parseColor(status.colorHex)).copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = String.format(Locale.US, "%.3f%s", value, unit),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
            Spacer(modifier = Modifier.height(6.dp))

            // Badge status
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(android.graphics.Color.parseColor(status.colorHex)).copy(alpha = 0.15f))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = status.label,
                    color = Color(android.graphics.Color.parseColor(status.colorHex)),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Exquisite Custom Spectrogram Reflectance Canvas Chart
 */
@Composable
fun ReflectanceChart(mapData: Map<Int, Double>) {
    val wavelengths = P7Protocol.WAVELENGTHS
    val maxReflectance = 1.0

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .background(Color(0xFFF8FAF6), RoundedCornerShape(16.dp))
            .border(0.5.dp, Color(0xFFC2C9BD), RoundedCornerShape(16.dp))
            .padding(top = 16.dp, end = 16.dp, bottom = 24.dp, start = 36.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height

            // 1. Draw Grid lines and Y axis label rules
            val yLines = 4
            for (i in 0..yLines) {
                val y = height * i / yLines
                drawLine(
                    color = Color(0xFFC2C9BD).copy(alpha = 0.4f),
                    start = Offset(0f, y),
                    end = Offset(width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // 2. Plot lines and dots
            val points = wavelengths.mapIndexed { idx, wl ->
                val r = mapData[wl] ?: 0.0
                val x = if (wavelengths.size > 1) {
                    width * idx / (wavelengths.size - 1)
                } else {
                    width / 2f
                }
                val y = height - (r / maxReflectance * height).toFloat().coerceIn(0f, height)
                Offset(x, y)
            }

            // Draw connecting path
            val path = Path().apply {
                if (points.isNotEmpty()) {
                    moveTo(points[0].x, points[0].y)
                    for (i in 1 until points.size) {
                        // Smooth curves or direct lines
                        lineTo(points[i].x, points[i].y)
                    }
                }
            }

            // Draw line
            drawPath(
                path = path,
                color = Color(0xFF386A20), // Professional Polish Green
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            // Draw point circles on top of the spectrum
            points.forEachIndexed { idx, point ->
                // Colorful circles depending on wavelength wavelength visual approximation
                val dotColor = when (wavelengths[idx]) {
                    410, 435 -> Color(0xFF4A148C) // Violet
                    460, 485 -> Color(0xFF0D47A1) // Blue
                    510, 535, 560 -> Color(0xFF386A20) // Green
                    585, 610 -> Color(0xFFE65100) // Orange
                    645, 680 -> Color(0xFFB71C1C) // Red
                    else -> Color(0xFF37474F) // Near InfraRed (Invisible)
                }

                drawCircle(
                    color = dotColor,
                    radius = 4.dp.toPx(),
                    center = point
                )
                // Outer glow ring
                drawCircle(
                    color = Color.White,
                    radius = 2.dp.toPx(),
                    center = point
                )
            }
        }

        // Draw dynamic overlay labels on bottom
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .offset(y = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("410nm(蓝)", fontSize = 9.sp, color = Color.Gray)
            Text("560nm(绿)", fontSize = 9.sp, color = Color.Gray)
            Text("680nm(红)", fontSize = 9.sp, color = Color.Gray)
            Text("940nm(近红)", fontSize = 9.sp, color = Color.Gray)
        }

        // Draw Y axis labels on the left outside
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (-32).dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            val yLabels = listOf("100%", "75%", "50%", "25%", "0%")
            yLabels.forEach { label ->
                Text(label, fontSize = 8.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(21.dp)) // Approximate layout spacing
            }
        }
    }
}

@Composable
fun EquationModelTab(viewModel: SpectrometerViewModel) {
    val scrollState = rememberScrollState()
    val useLiteralFormula by viewModel.useLiteralFormula.collectAsState()
    val handshakeKey by viewModel.handshakeKey.collectAsState()
    val handshakeTerminalType by viewModel.handshakeTerminalType.collectAsState()
    var handshakeInput by remember(handshakeKey) { mutableStateOf(handshakeKey) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Explanatory Model Concept Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color(0xFFC2C9BD))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "多元估算回归与.pkl适配说明",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "光谱物理仪返回的是各关键通道波谱的能量反射数，系统利用预载模型解算得到养分。模型文件在 Python 里通常保存为 .pkl。要在安卓快速验证，主要有两种工程路径：",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = Color(0xFF191C19)
                )
                Spacer(modifier = Modifier.height(8.dp))

                HorizontalDivider(color = Color(0xFFC2C9BD))

                Spacer(modifier = Modifier.height(10.dp))

                ModelOptionItem(
                    title = "路径 A: 提取 PLSR (偏最小二乘) 权重矩阵系数 (推荐 ⚡)",
                    desc = "在您的 Python 训练脚本中，通过 model.coef_ 和 model.intercept_ 提取 18 波段的权重值，代入下方线性公式。此方法具有计算零延迟、零依赖的优势，已默认在本客户端整合。"
                )

                Spacer(modifier = Modifier.height(8.dp))

                ModelOptionItem(
                    title = "路径 B: ONNX 深度 learning 推理引擎转换",
                    desc = "若模型采用多层感知机(MLP)或RandomForest，请在 Python 调用 `skl2onnx` 转换为 `.onnx`。并在 Android Gradle 引入 `microsoft.onnxruntime` 依赖进行直接加载读取。"
                )
            }
        }

        // Formula Setup Option Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color(0xFFC2C9BD))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "1. 反射率计算公式算法选择",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color(0xFF191C19)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = useLiteralFormula,
                        onClick = { viewModel.setUseLiteralFormula(true) },
                        modifier = Modifier.testTag("formula_literal_radio")
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("指定协议公式：(样品 + 暗电流)/(白板 - 暗电流) * 系数", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF191C19))
                        Text("依本设备出厂规范，分子端叠加噪声偏置", fontSize = 10.sp, color = Color.Gray)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = !useLiteralFormula,
                        onClick = { viewModel.setUseLiteralFormula(false) },
                        modifier = Modifier.testTag("formula_standard_radio")
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("标准减法消噪公式：(样品 - 暗电流)/(白板 - 暗电流) * 系数", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF191C19))
                        Text("科研常用光谱减法差分算法", fontSize = 10.sp, color = Color.Gray)
                    }
                }
            }
        }

        // Handshake Key Setup Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color(0xFFC2C9BD))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "2. 蓝牙连接握手安全密钥配置",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = Color(0xFF191C19)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "高精度光谱仪连接需要通过安全握手校验。若连接异常红灯、显示错误告警：key verification failed，表示该批次校验密钥已更新或不正确。请在此修改为仪器专用的16位授权密钥（默认：LJ73BHGSTF23GD65）：",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = handshakeInput,
                        onValueChange = { handshakeInput = it },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("handshake_key_input"),
                        singleLine = true,
                        placeholder = { Text("输入16位配对密钥", fontSize = 12.sp) },
                        textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                    )
                    Button(
                        onClick = {
                            viewModel.setHandshakeKey(handshakeInput.trim())
                        },
                        modifier = Modifier.testTag("handshake_key_save_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("保存密钥", fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = Color(0xFFEEEEEE))
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "无线握手协议终结符格式 (硬件兼容层级)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = Color(0xFF191C19)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "不同固件的光谱仪串口对端接收策略不同，若密钥匹配但仍报 Verification Failed 错，说明是 C 字符断句问题，请切换为以下终结符格式后再次连接：",
                    fontSize = 11.sp,
                    color = Color.Gray,
                    lineHeight = 15.sp
                )
                Spacer(modifier = Modifier.height(8.dp))

                val lineEndFormats = listOf(
                    0 to "C 语言标准空字符终止符 (\\0) - 适用于大多数标准设备",
                    1 to "无特殊终止符 (原始 16 字节 ASCII) - 适用于较新定制固件",
                    2 to "回车换行终止符 (\\r\\n) - 适用于AT指令串口解析设备",
                    3 to "单换行终止符 (\\n) - 适用于简易MCU字符终端设备"
                )

                lineEndFormats.forEach { (typeId, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setHandshakeTerminalType(typeId) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = (handshakeTerminalType == typeId),
                            onClick = { viewModel.setHandshakeTerminalType(typeId) }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(label, fontSize = 11.sp, color = Color(0xFF191C19))
                    }
                }
            }
        }

        // Coefficient settings playground (Pedagogical UI)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color(0xFFC2C9BD))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "3. 交互式模型校准面板 (PLC Regression Coefficients)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "您可在下方直接预览及动态调整 N-P-K 估算模型的截距常数(Intercept)，校准现场偏差值：",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Adjust Nitrogen Intercept
                var nIntercept by remember { mutableStateOf(NutrientModel.nitrogenIntercept.toString()) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("氮(N) 主模型截距: ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF191C19))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextField(
                            value = nIntercept,
                            onValueChange = {
                                nIntercept = it
                                it.toDoubleOrNull()?.let { d -> NutrientModel.nitrogenIntercept = d }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .width(100.dp)
                                .height(50.dp)
                                .testTag("n_intercept_input"),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFFF0F2EC),
                                unfocusedContainerColor = Color(0xFFF8FAF6),
                                focusedIndicatorColor = Color(0xFF386A20),
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Adjust Phosphorus Intercept
                var pIntercept by remember { mutableStateOf(NutrientModel.phosphorusIntercept.toString()) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("磷(P) 主模型截距: ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF191C19))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextField(
                            value = pIntercept,
                            onValueChange = {
                                pIntercept = it
                                it.toDoubleOrNull()?.let { d -> NutrientModel.phosphorusIntercept = d }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .width(100.dp)
                                .height(50.dp)
                                .testTag("p_intercept_input"),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFFF0F2EC),
                                unfocusedContainerColor = Color(0xFFF8FAF6),
                                focusedIndicatorColor = Color(0xFF386A20),
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Adjust Potassium Intercept
                var kIntercept by remember { mutableStateOf(NutrientModel.potassiumIntercept.toString()) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("钾(K) 主模型截距: ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF191C19))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextField(
                            value = kIntercept,
                            onValueChange = {
                                kIntercept = it
                                it.toDoubleOrNull()?.let { d -> NutrientModel.potassiumIntercept = d }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .width(100.dp)
                                .height(50.dp)
                                .testTag("k_intercept_input"),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFFF0F2EC),
                                unfocusedContainerColor = Color(0xFFF8FAF6),
                                focusedIndicatorColor = Color(0xFF386A20),
                                unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                    }
                }
            }
        }

        // Export Helper Code
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF191C19))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Python .pkl 提取系数代码参考",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color(0xFFF5E296)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "复制下方 Python 程序，即可将在本地训练的 PLSRegression 模型直接映射为 Kotlin 微权重数组：",
                    fontSize = 11.sp,
                    color = Color.LightGray
                )
                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "import joblib\n" +
                               "model = joblib.load('N_model.pkl')\n" +
                               "print('Intercept:', model.intercept_)\n" +
                               "print('Coefficients:')\n" +
                               "for wl, coef in zip([410, 435, 460, 485, 510, 535, 560, 585, 610, 645, 680, 705, 730, 760, 810, 860, 900, 940], model.coef_):\n" +
                               "    print(f'WL {wl}: {coef}')",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = Color(0xFFD7E8CD)
                    )
                }
            }
        }
    }
}

@Composable
fun ModelOptionItem(title: String, desc: String) {
    Column {
        Text(text = title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF386A20))
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = desc, fontSize = 11.sp, color = Color.Gray, lineHeight = 16.sp)
    }
}

@Composable
fun HistoryTab(viewModel: SpectrometerViewModel) {
    val historyList by viewModel.historyList.collectAsState()
    val sdf = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }

    var selectedHistoryDetail by remember { mutableStateOf<MeasurementEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "农田历史养分归档 (${historyList.size} 组)",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.primary
            )

            if (historyList.isNotEmpty()) {
                TextButton(
                    onClick = { viewModel.clearAllHistories() },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFBA1A1A)),
                    modifier = Modifier.testTag("clear_all_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.DeleteSweep, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("清空归档", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (historyList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = "No History",
                        tint = Color(0xFFC2C9BD),
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("无本地历史保存记录", fontSize = 13.sp, color = Color.Gray)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(historyList) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedHistoryDetail = item }
                            .testTag("history_item_card_${item.id}"),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, Color(0xFFC2C9BD))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = Color(0xFF191C19)
                                )
                                IconButton(
                                    onClick = { viewModel.deleteHistoryItem(item) },
                                    modifier = Modifier
                                        .size(24.dp)
                                        .testTag("delete_item_button_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = Color(0xFFBA1A1A),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = sdf.format(Date(item.timestamp)),
                                fontSize = 10.sp,
                                color = Color.Gray
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            // Simplified raw NPK parameters
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFFD7E8CD), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(text = "N: ${String.format(Locale.US, "%.3f%%", item.nitrogen)}", fontSize = 10.sp, color = Color(0xFF101F0A), fontWeight = FontWeight.Bold)
                                }
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFFF5E296), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(text = "P: ${String.format(Locale.US, "%.3f%%", item.phosphorus)}", fontSize = 10.sp, color = Color(0xFF201C00), fontWeight = FontWeight.Bold)
                                }
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFFE1E3DE), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(text = "K: ${String.format(Locale.US, "%.3f%%", item.potassium)}", fontSize = 10.sp, color = Color(0xFF191C19), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Detail Pop up Popup Dialog
    if (selectedHistoryDetail != null) {
        val item = selectedHistoryDetail!!
        AlertDialog(
            onDismissRequest = { selectedHistoryDetail = null },
            title = {
                Text(
                    text = item.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(text = "采集时间: ${sdf.format(Date(item.timestamp))}", fontSize = 11.sp, color = Color.Gray)
                    HorizontalDivider(color = Color(0xFFC2C9BD))

                    Text(text = "📊 养分测算细节：", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF191C19))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(Color(0xFFD7E8CD), RoundedCornerShape(6.dp))
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("氮(N): ${String.format(Locale.US, "%.2f%%", item.nitrogen)}", fontSize = 11.sp, color = Color(0xFF101F0A), fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(Color(0xFFF5E296), RoundedCornerShape(6.dp))
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("磷(P): ${String.format(Locale.US, "%.2f%%", item.phosphorus)}", fontSize = 11.sp, color = Color(0xFF201C00), fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(Color(0xFFE1E3DE), RoundedCornerShape(6.dp))
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("钾(K): ${String.format(Locale.US, "%.2f%%", item.potassium)}", fontSize = 11.sp, color = Color(0xFF191C19), fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(text = "📈 18关键谱区反射率曲线映射：", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF191C19))
                    val reflList = item.getReflectanceList()
                    val mappedReflectance = P7Protocol.WAVELENGTHS.mapIndexed { idx, wl ->
                        wl to (reflList.getOrNull(idx) ?: 0.0)
                    }.toMap()

                    ReflectanceChart(mapData = mappedReflectance)
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedHistoryDetail = null }) {
                    Text("返回列表", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}
