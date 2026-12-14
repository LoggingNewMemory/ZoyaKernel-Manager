/*
 * ZoyaKernel Manager
 * Copyright (C) 2026 Kana Wesley Yamada
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package kana.wesley.yamada.zoyakernel.manager

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kana.wesley.yamada.zoyakernel.manager.ui.theme.CardDark
import kana.wesley.yamada.zoyakernel.manager.ui.theme.GoogleSansFlex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ZoyaTerminalScreen(onNavigateBack: () -> Unit = {}) {
    BackHandler(onBack = onNavigateBack)

    val coroutineScope = rememberCoroutineScope()
    var commandInput by remember { mutableStateOf("") }
    var terminalLogs by remember {
        mutableStateOf(
            listOf(
                "ZoyaKernel Terminal Emulator [Root Shell]",
                "Type commands below or use quick action chips.",
                "---"
            )
        )
    }
    var isRunning by remember { mutableStateOf(false) }
    val outputScrollState = rememberScrollState()

    fun execute(cmd: String) {
        try {
            val trimmed = cmd.trim()
            if (trimmed.isEmpty()) return
            if (trimmed.equals("clear", ignoreCase = true)) {
                terminalLogs = emptyList()
                commandInput = ""
                return
            }

            commandInput = ""
            terminalLogs = terminalLogs + "# $trimmed"
            isRunning = true

            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val result = ZoyaKernelIoctl.runTerminalCommand(trimmed)
                    withContext(Dispatchers.Main) {
                        terminalLogs = terminalLogs + result
                        isRunning = false
                    }
                } catch (e: Throwable) {
                    withContext(Dispatchers.Main) {
                        terminalLogs = terminalLogs + "Error: ${e.message ?: "Execution failed"}"
                        isRunning = false
                    }
                }
            }
        } catch (e: Throwable) {
            isRunning = false
        }
    }

    LaunchedEffect(terminalLogs.size, isRunning) {
        if (terminalLogs.isNotEmpty()) {
            try {
                outputScrollState.animateScrollTo(outputScrollState.maxValue)
            } catch (e: Throwable) {
                // Ignore animation cancellation
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {

        // Quick Command Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val quickCmds = listOf("id", "uname -a", "ls -la /data/ZoyaKernel", "cat /proc/version", "clear")
            quickCmds.forEach { cmd ->
                SuggestionChip(
                    onClick = { execute(cmd) },
                    label = {
                        Text(
                            text = cmd,
                            fontFamily = GoogleSansFlex,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = CardDark
                    ),
                    border = SuggestionChipDefaults.suggestionChipBorder(
                        enabled = true,
                        borderColor = Color(0xFF3D342C)
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Output Console Box
        val selectionColors = remember {
            TextSelectionColors(
                handleColor = Color(0xFFD4A373),
                backgroundColor = Color(0xFFD4A373).copy(alpha = 0.35f)
            )
        }
        val formattedOutput = remember(terminalLogs) {
            buildAnnotatedString {
                terminalLogs.forEachIndexed { index, log ->
                    val isCmd = log.startsWith("# ")
                    withStyle(
                        SpanStyle(
                            color = if (isCmd) Color(0xFFD4A373) else Color(0xFFE6EDF3),
                            fontWeight = if (isCmd) FontWeight.Medium else FontWeight.Normal
                        )
                    ) {
                        append(log)
                    }
                    if (index < terminalLogs.lastIndex) {
                        append("\n")
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF120F0D), RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFF3D342C), RoundedCornerShape(12.dp))
                .padding(16.dp)
        ) {
            CompositionLocalProvider(LocalTextSelectionColors provides selectionColors) {
                SelectionContainer(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(outputScrollState)
                    ) {
                        if (formattedOutput.isNotEmpty()) {
                            Text(
                                text = formattedOutput,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (isRunning) {
                            DisableSelection {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        color = Color(0xFF9FB878),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Running...",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 12.sp,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Input Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = commandInput,
                onValueChange = { newText ->
                    commandInput = newText.filter { it != '\n' && it != '\r' }
                },
                placeholder = {
                    Text(
                        text = "Enter command...",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(
                    onSend = {
                        val cmd = commandInput.trim()
                        if (cmd.isNotEmpty() && !isRunning) {
                            execute(cmd)
                        }
                    }
                ),
                textStyle = LocalTextStyle.current.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    color = Color.White
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFFD4A373),
                    unfocusedBorderColor = Color(0xFF3D342C),
                    focusedContainerColor = CardDark,
                    unfocusedContainerColor = CardDark
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .onKeyEvent { keyEvent ->
                        if (keyEvent.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_ENTER) {
                            if (keyEvent.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                                val cmd = commandInput.trim()
                                if (cmd.isNotEmpty() && !isRunning) {
                                    execute(cmd)
                                }
                            }
                            true
                        } else {
                            false
                        }
                    }
            )

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = { execute(commandInput) },
                enabled = commandInput.isNotBlank() && !isRunning,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF7B6B43),
                    disabledContainerColor = Color(0xFF2C251F)
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Run",
                    fontFamily = GoogleSansFlex,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color.White
                )
            }
        }
    }
}
