import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.Dispatchers.Main
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import net.querz.nbt.io.NBTUtil
import net.querz.nbt.tag.CompoundTag
import net.querz.nbt.tag.ListTag
import net.querz.nbt.tag.StringTag

// 添加实验性API的OptIn注解
@OptIn(ExperimentalMaterialApi::class)
@Composable
@Preview
fun App() {
    MaterialTheme {
        var currentScreen by remember { mutableStateOf(Screen.FileInput) }
        var filePath1 by remember { mutableStateOf("") }
        var filePath2 by remember { mutableStateOf("") }
        var litematic: CompoundTag? by remember { mutableStateOf(null) }
        var map: JsonObject? by remember { mutableStateOf(null) }
        var errorMessage by remember { mutableStateOf("") }
        var showMissingIdDialog by remember { mutableStateOf(false) }
        var currentId by remember { mutableStateOf("") }
        var mapObject by remember { mutableStateOf(JsonObject(emptyMap())) }
        // 添加日志列表状态
        var logs by remember { mutableStateOf<List<String>>(emptyList()) }
        // 添加日志记录函数
        val addLog = { message: String ->
            logs = logs + "${java.time.LocalDateTime.now().toString().substring(0, 19)}: $message"
        }

        // 添加处理状态相关变量
        var isProcessing by remember { mutableStateOf(false) }
        var statusMessage by remember { mutableStateOf("准备就绪") }
        var litematicTag by remember { mutableStateOf<CompoundTag?>(null) }
        var blockStatePalette by remember { mutableStateOf<ListTag<CompoundTag>?>(null) }
        var currentIndex by remember { mutableStateOf(0) }
        var modifiedLitematic by remember { mutableStateOf<CompoundTag?>(null) }
        var processedCount by remember { mutableStateOf(0) }
        var updatedCount by remember { mutableStateOf(0) }
        
        // 添加未处理ID列表状态
        var pendingIds by remember { mutableStateOf<List<String>>(emptyList()) }
        var showPendingIdsDialog by remember { mutableStateOf(false) }
        
        // 添加待保存数据状态
        var pendingLitematicSave by remember { mutableStateOf<CompoundTag?>(null) }
        var pendingMapSave by remember { mutableStateOf<JsonObject?>(null) }
        var showSaveConfirmation by remember { mutableStateOf(false) }

        Row(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                when (currentScreen) {
                    Screen.FileInput -> FileInputScreen(
                        onNavigateToEditor = { path1, path2 ->
                            filePath1 = path1
                            filePath2 = path2
                            currentScreen = Screen.Editor
                        },
                        onError = { error -> errorMessage = error }
                    )
                    
                    Screen.Editor -> EditorScreen(
                        filePath1 = filePath1,
                        filePath2 = filePath2,
                        onProcessFiles = { litematicTag, mapData ->
                            litematic = litematicTag
                            mapObject = mapData
                            true
                        },
                        onShowMissingIdDialog = { id ->
                            currentId = id
                            showMissingIdDialog = true
                        },
                        onSave = { modifiedLitematic ->
                            try {
                                // 修改为不自动保存，而是提示用户保存
                                statusMessage = "处理完成，点击保存按钮保存更改"
                                addLog("文件处理完成，等待用户确认保存")
                                pendingLitematicSave = modifiedLitematic
                                pendingMapSave = mapObject
                                isProcessing = false
                                true
                            } catch (e: Exception) {
                                errorMessage = "保存文件失败: ${e.message}"
                                false
                            }
                        },
                        // 传递日志记录函数
                        onLog = addLog,
                        // 传递处理状态
                        isProcessing = isProcessing,
                        statusMessage = statusMessage,
                        onStartProcessing = { 
                            isProcessing = true
                            statusMessage = "正在处理文件..."
                            addLog("开始处理文件")
                        },
                        onFinishProcessing = {
                            isProcessing = false
                        },
                        // 传递处理控制函数
                        setLitematicTag = { tag -> litematicTag = tag },
                        setBlockStatePalette = { palette -> blockStatePalette = palette },
                        setModifiedLitematic = { litematic -> modifiedLitematic = litematic },
                        setCurrentIndex = { index -> currentIndex = index },
                        setProcessedCount = { count -> processedCount = count },
                        setUpdatedCount = { count -> updatedCount = count },
                        getStatusMessage = { statusMessage },
                        setStatusMessage = { message -> statusMessage = message }
                    )
                }
            }
            
            // 添加日志显示面板
            Divider(Modifier.fillMaxHeight().width(1.dp))
            Column(
                modifier = Modifier
                    .width(300.dp)
                    .fillMaxHeight()
                    .padding(8.dp)
            ) {
                Text("操作日志", style = MaterialTheme.typography.h6)
                Spacer(Modifier.height(8.dp))
                // 日志显示区域
                Box(modifier = Modifier.weight(1f)) {
                    LogDisplay(logs)
                }
                // 清除日志按钮
                Button(
                    onClick = { logs = emptyList() },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("清除日志")
                }
                
                // 添加处理未完成ID的按钮
                if (!isProcessing && pendingIds.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { showPendingIdsDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("处理未完成的ID (${pendingIds.size})")
                    }
                }
                
                // 添加保存按钮
                if (!isProcessing && (pendingLitematicSave != null || pendingMapSave != null)) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { showSaveConfirmation = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(backgroundColor = MaterialTheme.colors.primary)
                    ) {
                        Text("保存更改")
                    }
                }
            }
        }

        if (showMissingIdDialog) {
            MissingIdDialog(
                id = currentId,
                onConfirm = { newId, addProperties ->
                    // 更新map.json文件
                    val updatedMap = mapObject.toMutableMap()
                    val newEntry = mutableMapOf<String, JsonElement>()
                    newEntry["new_id"] = JsonPrimitive(newId)
                    if (addProperties.isNotEmpty()) {
                        newEntry["add"] = Json.parseToJsonElement(JsonObject(addProperties).toString())
                    }
                    updatedMap[currentId] = Json.parseToJsonElement(JsonObject(newEntry).toString())
                    mapObject = JsonObject(updatedMap)
                    
                    // 保存更新后的map.json
                    try {
                        val jsonString = Json.encodeToString(JsonObject.serializer(), mapObject)
                        File(filePath2).writeText(jsonString)
                    } catch (e: Exception) {
                        errorMessage = "更新map.json失败: ${e.message}"
                    }
                    
                    showMissingIdDialog = false
                    // 从待处理列表中移除已处理的ID
                    pendingIds = pendingIds.filter { it != currentId }
                    
                    // 继续处理
                    if (isProcessing && litematicTag != null && blockStatePalette != null) {
                        // 重新开始处理（从当前索引开始）
                        processElements(
                            litematicTag!!,
                            blockStatePalette!!,
                            mapObject,
                            modifiedLitematic!!,
                            filePath1,
                            filePath2,
                            currentIndex,
                            processedCount,
                            updatedCount,
                            { message -> statusMessage = message },
                            addLog,
                            { count -> processedCount = count },
                            { count -> updatedCount = count },
                            { index -> currentIndex = index },
                            { litematic -> modifiedLitematic = litematic },
                            { isProcessing = it },
                            { id -> 
                                currentId = id
                                showMissingIdDialog = true
                                // 将ID添加到待处理列表
                                if (!pendingIds.contains(id)) {
                                    pendingIds = pendingIds + id
                                }
                            },
                            { modifiedLitematic -> 
                                // 修改为不自动保存，而是提示用户保存
                                statusMessage = "处理完成，点击保存按钮保存更改"
                                addLog("文件处理完成，等待用户确认保存")
                                pendingLitematicSave = modifiedLitematic
                                pendingMapSave = mapObject
                                isProcessing = false
                            }
                        )
                    }
                },
                onDismiss = { 
                    showMissingIdDialog = false
                    // 将ID添加到待处理列表，以便稍后处理
                    if (!pendingIds.contains(currentId)) {
                        pendingIds = pendingIds + currentId
                    }
                }
            )
        }
        
        // 添加显示待处理ID列表的对话框
        if (showPendingIdsDialog) {
            AlertDialog(
                onDismissRequest = { showPendingIdsDialog = false },
                title = { Text("未处理的ID") },
                text = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text("以下ID需要处理:")
                        Spacer(Modifier.height(8.dp))
                        
                        if (pendingIds.isEmpty()) {
                            Text("没有待处理的ID")
                        } else {
                            pendingIds.forEach { id ->
                                Text(
                                    text = id,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp)
                                        .clickable {
                                            currentId = id
                                            showMissingIdDialog = true
                                            showPendingIdsDialog = false
                                        }
                                        .padding(8.dp),
                                    style = MaterialTheme.typography.body2
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { showPendingIdsDialog = false }
                    ) {
                        Text("关闭")
                    }
                }
            )
        }

        // 添加保存确认对话框
        if (showSaveConfirmation) {
            AlertDialog(
                onDismissRequest = { showSaveConfirmation = false },
                title = { Text("保存更改") },
                text = { Text("是否要保存对.litematic文件和map.json文件的更改？") },
                confirmButton = {
                    Button(
                        onClick = {
                            try {
                                // 保存.litematic文件
                                if (pendingLitematicSave != null) {
                                    NBTUtil.write(pendingLitematicSave!!, File(filePath1))
                                    addLog("litematic文件保存成功")
                                }
                                
                                // 保存map.json文件
                                if (pendingMapSave != null) {
                                    val jsonString = Json.encodeToString(JsonObject.serializer(), pendingMapSave!!)
                                    File(filePath2).writeText(jsonString)
                                    addLog("map.json文件保存成功")
                                }
                                
                                statusMessage = "文件保存成功"
                                pendingLitematicSave = null
                                pendingMapSave = null
                                showSaveConfirmation = false
                            } catch (e: Exception) {
                                errorMessage = "保存文件失败: ${e.message}"
                                addLog("文件保存失败: ${e.message}")
                                showSaveConfirmation = false
                            }
                        }
                    ) {
                        Text("保存")
                    }
                },
                dismissButton = {
                    Button(
                        onClick = { showSaveConfirmation = false }
                    ) {
                        Text("取消")
                    }
                }
            )
        }

        if (errorMessage.isNotEmpty()) {
            AlertDialog(
                onDismissRequest = { errorMessage = "" },
                title = { Text("错误") },
                text = { Text(errorMessage) },
                confirmButton = {
                    Button(onClick = { errorMessage = "" }) {
                        Text("确定")
                    }
                }
            )
        }
    }
}

// 添加处理元素的函数
fun processElements(
    litematic: CompoundTag,
    blockStatePalette: ListTag<CompoundTag>,
    map: JsonObject,
    modifiedLitematic: CompoundTag,
    filePath1: String,
    filePath2: String,
    startIndex: Int,
    initialProcessedCount: Int,
    initialUpdatedCount: Int,
    setStatusMessage: (String) -> Unit,
    addLog: (String) -> Unit,
    setProcessedCount: (Int) -> Unit,
    setUpdatedCount: (Int) -> Unit,
    setCurrentIndex: (Int) -> Unit,
    setModifiedLitematic: (CompoundTag) -> Unit,
    setIsProcessing: (Boolean) -> Unit,
    onShowMissingIdDialog: (String) -> Unit,
    onSave: (CompoundTag) -> Unit
) {
    var processedCount = initialProcessedCount
    var updatedCount = initialUpdatedCount
    
    Thread {
        try {
            val modifiedRegions = modifiedLitematic.getCompoundTag("Regions")
            val fileNameWithoutExtension = File(filePath1).nameWithoutExtension
            val modifiedTargetRegion = modifiedRegions.getCompoundTag(fileNameWithoutExtension)
            // 修复: 添加类型转换
            val modifiedBlockStatePalette = modifiedTargetRegion.getListTag("BlockStatePalette").asCompoundTagList()
            
            for (i in startIndex until modifiedBlockStatePalette.size()) {
                val element = modifiedBlockStatePalette[i]
                val nameTag = element.getString("Name")
                
                if (nameTag != null) {
                    processedCount++
                    setProcessedCount(processedCount)
                    setCurrentIndex(i)
                    
                    var id = nameTag
                    
                    // 如果id以npu:开头，则去掉前缀
                    if (id.startsWith("npu:")) {
                        val originalId = id
                        id = id.substring(4)
                        addLog("移除前缀: $originalId -> $id")
                    }
                    else {
                        addLog("非NPU模组内容: $id ，跳过")
                        continue
                    }
                    
                    // 检查map中是否存在该id
                    val mapper = map[id]
                    if (mapper == null) {
                        // 弹出对话框要求用户输入信息，并暂停处理
                        onShowMissingIdDialog(id)
                        return@Thread
                    }
                    
                    val mapperObj = mapper.jsonObject
                    
                    // 更新Name标签值
                    val newId = mapperObj["new_id"]?.jsonPrimitive?.content
                    if (newId != null) {
                        element.put("Name", StringTag("npu:$newId"))
                        addLog("更新ID: npu:$id -> npu:$newId")
                        updatedCount++
                        setUpdatedCount(updatedCount)
                    }
                    
                    // 检查是否有add键
                    val addElement = mapperObj["add"]
                    if (addElement != null) {
                        val addObj = addElement.jsonObject
                        
                        // 获取或创建Properties标签
                        var properties = element.getCompoundTag("Properties")
                        if (properties == null) {
                            properties = CompoundTag()
                            element.put("Properties", properties)
                            addLog("为ID '$id' 创建Properties标签")
                        }
                        
                        // 添加键值对
                        for ((key, value) in addObj) {
                            properties.putString(key, value.jsonPrimitive.content)
                            addLog("添加属性: $key = ${value.jsonPrimitive.content}")
                        }
                    }
                }
            }
            
            addLog("处理完成: 共处理 $processedCount 个条目，更新 $updatedCount 个条目")
            // 修改为不自动保存，而是提示用户保存
            setStatusMessage("处理完成，点击保存按钮保存更改")
            addLog("文件处理完成，等待用户确认保存")
            onSave(modifiedLitematic)
        } catch (e: Exception) {
            setStatusMessage("处理过程中出错: ${e.message}")
            addLog("处理过程中出错: ${e.message}")
            e.printStackTrace()
            setIsProcessing(false)
        }
    }.start()
}

// 添加日志显示组件
@Composable
fun LogDisplay(logs: List<String>) {
    val scrollState = rememberScrollState()
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(4.dp)
    ) {
        logs.forEach { log ->
            Text(
                text = log,
                style = MaterialTheme.typography.caption,
                modifier = Modifier.padding(2.dp)
            )
        }
    }
    
    // 自动滚动到底部
    LaunchedEffect(logs.size) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }
}

@Composable
fun FileInputScreen(
    onNavigateToEditor: (String, String) -> Unit,
    onError: (String) -> Unit
) {
    var litematicPath by remember { mutableStateOf("") }
    var mapJsonPath by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("文件路径输入", style = MaterialTheme.typography.h5)
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // 修复: 使用 width(IntrinsicSize.Max) 替代 maximumWidth 来限制最大宽度
        TextField(
            value = litematicPath,
            onValueChange = { litematicPath = it },
            label = { Text(".litematic 文件路径") },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        TextField(
            value = mapJsonPath,
            onValueChange = { mapJsonPath = it },
            label = { Text("map.json 文件路径") },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Button(
            onClick = {
                if (litematicPath.isBlank() || mapJsonPath.isBlank()) {
                    onError("请填写所有文件路径")
                    return@Button
                }
                
                val litematicFile = File(litematicPath)
                val mapJsonFile = File(mapJsonPath)
                
                if (!litematicFile.exists()) {
                    onError("找不到.litematic文件: ${litematicFile.absolutePath}")
                    return@Button
                }
                
                if (!mapJsonFile.exists()) {
                    onError("找不到map.json文件: ${mapJsonFile.absolutePath}")
                    return@Button
                }
                
                onNavigateToEditor(litematicPath, mapJsonPath)
            },
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .fillMaxWidth()
                .widthIn(max = 200.dp)
        ) {
            Text("确认")
        }
    }
}

@Composable
fun EditorScreen(
    filePath1: String,
    filePath2: String,
    onProcessFiles: (CompoundTag, JsonObject) -> Boolean,
    onShowMissingIdDialog: (String) -> Unit,
    onSave: (CompoundTag) -> Boolean,
    // 添加日志记录参数
    onLog: (String) -> Unit = {},
    // 添加处理状态参数
    isProcessing: Boolean = false,
    statusMessage: String = "准备就绪",
    onStartProcessing: () -> Unit = {},
    onFinishProcessing: () -> Unit = {},
    setLitematicTag: (CompoundTag) -> Unit = {},
    setBlockStatePalette: (ListTag<CompoundTag>) -> Unit = {},
    setModifiedLitematic: (CompoundTag) -> Unit = {},
    setCurrentIndex: (Int) -> Unit = {},
    setProcessedCount: (Int) -> Unit = {},
    setUpdatedCount: (Int) -> Unit = {},
    getStatusMessage: () -> String = { "准备就绪" },
    setStatusMessage: (String) -> Unit = {}
) {
    var showPathDialog by remember { mutableStateOf(false) }
    var pathDialogData by remember { mutableStateOf(PathDialogData("", "", false)) }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Text("编辑界面", style = MaterialTheme.typography.h5)
        Spacer(modifier = Modifier.height(16.dp))
        
        // 显示当前文件路径
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            elevation = 4.dp
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        ".litematic 文件路径:",
                        style = MaterialTheme.typography.subtitle1
                    )
                    Button(
                        onClick = {
                            pathDialogData = PathDialogData(filePath1, filePath2, true)
                            showPathDialog = true
                        },
                        enabled = !isProcessing
                    ) {
                        Text("修改")
                    }
                }
                Text(
                    filePath1,
                    style = MaterialTheme.typography.body2,
                    modifier = Modifier.padding(top = 4.dp)
                )
                
                Spacer(modifier = Modifier.height(12.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "map.json 文件路径:",
                        style = MaterialTheme.typography.subtitle1
                    )
                    Button(
                        onClick = {
                            pathDialogData = PathDialogData(filePath1, filePath2, false)
                            showPathDialog = true
                        },
                        enabled = !isProcessing
                    ) {
                        Text("修改")
                    }
                }
                Text(
                    filePath2,
                    style = MaterialTheme.typography.body2,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        Text(statusMessage)
        Spacer(modifier = Modifier.height(16.dp))

        // 修复: 使用 width(IntrinsicSize.Max) 替代 maximumWidth 来限制最大宽度
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .weight(1f, false)
                .widthIn(max = 800.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Button(
                onClick = {
                    onStartProcessing()
                    
                    try {
                        // 读取.litematic文件
                        val litematic = NBTUtil.read(File(filePath1)).tag as CompoundTag
                        onLog("成功读取.litematic文件: $filePath1")
                        
                        // 读取map.json文件
                        val mapJsonContent = File(filePath2).readText()
                        val map = Json.parseToJsonElement(mapJsonContent).jsonObject
                        onLog("成功读取map.json文件: $filePath2")
                        
                        if (!onProcessFiles(litematic, map)) {
                            setStatusMessage("文件处理失败")
                            onLog("文件处理失败")
                            onFinishProcessing()
                            return@Button
                        }
                        
                        // 获取无后缀文件名
                        val fileNameWithoutExtension = File(filePath1).nameWithoutExtension
                        onLog("文件名(无扩展名): $fileNameWithoutExtension")
                        
                        // 获取BlockStatePalette列表
                        val regions = litematic.getCompoundTag("Regions")
                        val targetRegion = regions.getCompoundTag(fileNameWithoutExtension)
                        // 修复: 添加类型转换
                        val blockStatePalette = targetRegion.getListTag("BlockStatePalette").asCompoundTagList()
                        onLog("获取BlockStatePalette，共${blockStatePalette.size()}个条目")
                        
                        // 初始化处理状态
                        val modifiedLitematic = litematic.clone()
                        setLitematicTag(litematic)
                        setBlockStatePalette(blockStatePalette)
                        setModifiedLitematic(modifiedLitematic)
                        setCurrentIndex(0)
                        setProcessedCount(0)
                        setUpdatedCount(0)
                        
                        // 开始处理元素
                        processElements(
                            litematic,
                            blockStatePalette,
                            map,
                            modifiedLitematic,
                            filePath1,
                            filePath2,
                            0,
                            0,
                            0,
                            setStatusMessage,
                            onLog,
                            setProcessedCount,
                            setUpdatedCount,
                            setCurrentIndex,
                            setModifiedLitematic,
                            { processing -> 
                                if (!processing) onFinishProcessing()
                            },
                            onShowMissingIdDialog,
                            { litematic -> 
                                try {
                                    if (onSave(litematic)) {
                                        setStatusMessage("处理完成并已保存")
                                        onLog("文件保存成功")
                                    } else {
                                        setStatusMessage("处理完成但保存失败")
                                        onLog("文件保存失败")
                                    }
                                } catch (e: Exception) {
                                    setStatusMessage("处理过程中出错: ${e.message}")
                                    onLog("处理过程中出错: ${e.message}")
                                    e.printStackTrace()
                                } finally {
                                    onFinishProcessing()
                                }
                            }
                        )
                    } catch (e: Exception) {
                        setStatusMessage("处理过程中出错: ${e.message}")
                        onLog("处理过程中出错: ${e.message}")
                        e.printStackTrace()
                        onFinishProcessing()
                    }
                },
                enabled = !isProcessing,
                modifier = Modifier
                    .padding(horizontal = 32.dp)
                    .fillMaxWidth()
                    .widthIn(max = 200.dp)
            ) {
                Text(if (isProcessing) "处理中..." else "开始处理")
            }
        }
    }
    
    // 路径修改对话框
    if (showPathDialog) {
        PathEditDialog(
            initialPath1 = pathDialogData.path1,
            initialPath2 = pathDialogData.path2,
            isEditingPath1 = pathDialogData.isEditingPath1,
            onConfirm = { newPath1, newPath2 ->
                // 这里可以添加更新路径的逻辑，但目前我们只是关闭对话框
                showPathDialog = false
            },
            onDismiss = { showPathDialog = false }
        )
    }
}

// 添加路径对话框数据类
data class PathDialogData(
    val path1: String,
    val path2: String,
    val isEditingPath1: Boolean
)

@Composable
fun PathEditDialog(
    initialPath1: String,
    initialPath2: String,
    isEditingPath1: Boolean,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var path1 by remember { mutableStateOf(initialPath1) }
    var path2 by remember { mutableStateOf(initialPath2) }
    var path1Error by remember { mutableStateOf(false) }
    var path2Error by remember { mutableStateOf(false) }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改文件路径") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                TextField(
                    value = path1,
                    onValueChange = {
                        path1 = it
                        path1Error = false
                    },
                    label = { Text(".litematic 文件路径") },
                    modifier = Modifier.fillMaxWidth(),
                    isError = path1Error
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                TextField(
                    value = path2,
                    onValueChange = {
                        path2 = it
                        path2Error = false
                    },
                    label = { Text("map.json 文件路径") },
                    modifier = Modifier.fillMaxWidth(),
                    isError = path2Error
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val file1Exists = path1.isBlank() || File(path1).exists()
                    val file2Exists = path2.isBlank() || File(path2).exists()
                    
                    path1Error = !file1Exists
                    path2Error = !file2Exists
                    
                    if (file1Exists && file2Exists) {
                        onConfirm(path1, path2)
                    }
                }
            ) {
                Text("确定")
            }
        },
        dismissButton = {
            Button(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

// 为MissingIdDialog添加实验性API的OptIn注解
@OptIn(ExperimentalMaterialApi::class)
@Composable
fun MissingIdDialog(
    id: String,
    onConfirm: (String, Map<String, JsonElement>) -> Unit,
    onDismiss: () -> Unit
) {
    var newId by remember { mutableStateOf("") }
    var addProperty1Key by remember { mutableStateOf("") }
    var addProperty1Value by remember { mutableStateOf("") }
    var addProperty2Key by remember { mutableStateOf("") }
    var addProperty2Value by remember { mutableStateOf("") }
    var addProperty3Key by remember { mutableStateOf("") }
    var addProperty3Value by remember { mutableStateOf("") }
    
    // 从资源文件读取选项列表
    val nameList = remember {
        try {
            val resource = Main::class.java.classLoader.getResource("name_list.txt")
            if (resource != null) {
                val lines = mutableListOf<String>()
                resource.openStream().use { stream ->
                    stream.bufferedReader().useLines { sequence ->
                        lines.addAll(sequence)
                    }
                }
                lines
            } else {
                println("无法找到资源文件: name_list.txt")
                emptyList()
            }
        } catch (e: Exception) {
            println("读取资源文件时出错: ${e.message}")
            emptyList()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("缺少ID映射") },
        text = {
            // 修复: 使用正确的垂直滚动修饰符名称
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text("未找到ID '$id' 的映射，请提供以下信息：")
                Spacer(modifier = Modifier.height(8.dp))
                
                // 修改下拉菜单实现，使其支持可编辑文本框
                var expanded by remember { mutableStateOf(false) }
                var filterText by remember { mutableStateOf("") }
                
                // 当用户直接输入文本时更新newId
                val updateNewId: (String) -> Unit = { text ->
                    filterText = text
                    newId = text
                }
                
                val filteredList = nameList.filter { 
                    filterText.isEmpty() || it.contains(filterText, ignoreCase = true) 
                }
                
                Box {
                    TextField(
                        value = newId,
                        onValueChange = updateNewId,
                        label = { Text("新ID值 (new_id)") },
                        modifier = Modifier
                            .fillMaxWidth(),
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "展开",
                                modifier = Modifier.clickable { expanded = !expanded }
                            )
                        }
                    )
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        filteredList.forEach { name ->
                            DropdownMenuItem(
                                onClick = {
                                    newId = name
                                    expanded = false
                                }
                            ) {
                                Text(name)
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                Text("新增属性值 (add) - 最多3个:")
                
                TextField(
                    value = addProperty1Key,
                    onValueChange = { addProperty1Key = it },
                    label = { Text("属性1 - 键") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = addProperty1Value,
                    onValueChange = { addProperty1Value = it },
                    label = { Text("属性1 - 值") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                TextField(
                    value = addProperty2Key,
                    onValueChange = { addProperty2Key = it },
                    label = { Text("属性2 - 键") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = addProperty2Value,
                    onValueChange = { addProperty2Value = it },
                    label = { Text("属性2 - 值") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                TextField(
                    value = addProperty3Key,
                    onValueChange = { addProperty3Key = it },
                    label = { Text("属性3 - 键") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = addProperty3Value,
                    onValueChange = { addProperty3Value = it },
                    label = { Text("属性3 - 值") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val addProperties = mutableMapOf<String, JsonElement>()
                    
                    if (addProperty1Key.isNotBlank() && addProperty1Value.isNotBlank()) {
                        addProperties[addProperty1Key] = JsonPrimitive(addProperty1Value)
                    }
                    
                    if (addProperty2Key.isNotBlank() && addProperty2Value.isNotBlank()) {
                        addProperties[addProperty2Key] = JsonPrimitive(addProperty2Value)
                    }
                    
                    if (addProperty3Key.isNotBlank() && addProperty3Value.isNotBlank()) {
                        addProperties[addProperty3Key] = JsonPrimitive(addProperty3Value)
                    }
                    
                    onConfirm(newId, addProperties)
                },
                // 修改启用条件：允许用户输入任意文本，只要不是空的即可
                enabled = newId.isNotBlank()
            ) {
                Text("确认")
            }
        },
        dismissButton = {
            Button(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

enum class Screen {
    FileInput,
    Editor
}

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Litematic编辑器",
        // 修复: 移除固定窗口大小，使其可以调整
        state = rememberWindowState()
    ) {
        App()
    }
}
