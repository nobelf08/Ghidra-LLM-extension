/* ###
 * IP: GHIDRA
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package llm.extension;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

import javax.swing.*;
import javax.swing.text.*;

import docking.ComponentProvider;
import ghidra.framework.plugintool.Plugin;
import ghidra.util.Msg;
import ghidra.app.script.GhidraScript;
import ghidra.app.script.GhidraScriptUtil;
import ghidra.app.script.ScriptManager;
import ghidra.framework.model.DomainObject;

public class LLMConsoleProvider extends ComponentProvider {
	
	private static final String LLM_URL = "https://integrate.api.nvidia.com/v1/chat/completions";
	private static final String API_KEY = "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";
	private static final String MODEL_NAME = "qwen/qwen2.5-coder-32b-instruct";
	
	private JPanel panel;
	private JTextPane consoleTextPane;
	private JTextField inputField;
	private JButton sendButton;
	private JButton clearButton;
	private JButton listScriptsButton;
	private StyledDocument consoleDoc;
	private LLMExtensionPlugin plugin;
	
	private Style normalStyle;
	private Style userStyle;
	private Style llmStyle;
	private Style errorStyle;
	private Style infoStyle;

	public LLMConsoleProvider(Plugin plugin, String owner) {
		super(plugin.getTool(), "LLM Console", owner);
		this.plugin = (LLMExtensionPlugin) plugin;
		buildPanel();
		createStyles();
		printToConsole("欢迎使用 Ghidra LLM 控制台!\n", infoStyle);
		printToConsole("输入 '/help' 查看可用命令\n", infoStyle);
		printToConsole("输入 '/list' 查看可用的Ghidra脚本\n", infoStyle);
		printToConsole("输入 '/run <script_name>' 运行指定的Ghidra脚本\n", infoStyle);
		printToConsole("直接输入消息与LLM对话\n\n", infoStyle);
	}

	private void buildPanel() {
		panel = new JPanel(new BorderLayout());
		
		// 创建控制台文本区域
		consoleTextPane = new JTextPane();
		consoleTextPane.setEditable(false);
		consoleDoc = consoleTextPane.getStyledDocument();
		JScrollPane consoleScrollPane = new JScrollPane(consoleTextPane);
		
		// 创建输入面板
		JPanel inputPanel = new JPanel(new BorderLayout());
		inputField = new JTextField();
		sendButton = new JButton("发送");
		clearButton = new JButton("清空");
		listScriptsButton = new JButton("脚本列表");
		
		// 添加输入字段监听器
		inputField.addActionListener(e -> handleUserInput());
		sendButton.addActionListener(e -> handleUserInput());
		clearButton.addActionListener(e -> clearConsole());
		listScriptsButton.addActionListener(e -> listAvailableScripts());
		
		// 布局输入面板
		JPanel buttonPanel = new JPanel(new FlowLayout());
		buttonPanel.add(sendButton);
		buttonPanel.add(listScriptsButton);
		buttonPanel.add(clearButton);
		
		inputPanel.add(inputField, BorderLayout.CENTER);
		inputPanel.add(buttonPanel, BorderLayout.EAST);
		
		// 添加到主面板
		panel.add(consoleScrollPane, BorderLayout.CENTER);
		panel.add(inputPanel, BorderLayout.SOUTH);
		
		setVisible(true);
	}
	
	private void createStyles() {
		normalStyle = consoleDoc.addStyle("Normal", null);
		StyleConstants.setForeground(normalStyle, Color.BLACK);
		
		userStyle = consoleDoc.addStyle("User", null);
		StyleConstants.setForeground(userStyle, Color.BLUE);
		StyleConstants.setBold(userStyle, true);
		
		llmStyle = consoleDoc.addStyle("LLM", null);
		StyleConstants.setForeground(llmStyle, new Color(0, 128, 0)); // 深绿色
		StyleConstants.setItalic(llmStyle, true);
		
		errorStyle = consoleDoc.addStyle("Error", null);
		StyleConstants.setForeground(errorStyle, Color.RED);
		StyleConstants.setBold(errorStyle, true);
		
		infoStyle = consoleDoc.addStyle("Info", null);
		StyleConstants.setForeground(infoStyle, Color.GRAY);
		StyleConstants.setItalic(infoStyle, true);
	}
	
	private void handleUserInput() {
		String input = inputField.getText().trim();
		if (input.isEmpty()) {
			return;
		}
		
		// 显示用户输入
		printToConsole(">>> " + input + "\n", userStyle);
		inputField.setText("");
		
		// 处理命令
		if (input.startsWith("/")) {
			handleCommand(input);
		} else {
			// 与LLM对话
			sendToLLM(input);
		}
	}
	
	private void handleCommand(String command) {
		if (command.equals("/help")) {
			printToConsole("可用命令:\n", infoStyle);
			printToConsole("  /help - 显示此帮助信息\n", infoStyle);
			printToConsole("  /list - 列出所有可用的Ghidra脚本\n", infoStyle);
			printToConsole("  /run <script_name> - 运行指定的Ghidra脚本\n", infoStyle);
			printToConsole("  /clear - 清空控制台\n", infoStyle);
			printToConsole("  直接输入消息与LLM对话\n\n", infoStyle);
		} else if (command.equals("/list")) {
			listAvailableScripts();
		} else if (command.equals("/clear")) {
			clearConsole();
		} else if (command.startsWith("/run ")) {
			String scriptName = command.substring(5).trim();
			if (!scriptName.isEmpty()) {
				runGhidraScript(scriptName);
			} else {
				printToConsole("错误: 请指定要运行的脚本名称\n", errorStyle);
			}
		} else {
			printToConsole("未知命令: " + command + "\n", errorStyle);
			printToConsole("输入 '/help' 查看可用命令\n", infoStyle);
		}
	}
	
	private void listAvailableScripts() {
		try {
			List<GhidraScript> scripts = GhidraScriptUtil.getScripts(plugin.getTool());
			printToConsole("可用的Ghidra脚本:\n", infoStyle);
			for (GhidraScript script : scripts) {
				String scriptName = script.getClass().getSimpleName();
				String scriptDescription = "无描述";
				try {
					scriptDescription = script.getDescription();
				} catch (Exception e) {
					// 忽略获取描述时的错误
				}
				printToConsole("  " + scriptName + " - " + scriptDescription + "\n", infoStyle);
			}
			printToConsole("\n", normalStyle);
		} catch (Exception e) {
			printToConsole("获取脚本列表时出错: " + e.getMessage() + "\n", errorStyle);
			Msg.error(this, "获取脚本列表时出错", e);
		}
	}
	
	private void runGhidraScript(String scriptName) {
		printToConsole("正在运行脚本: " + scriptName + "\n", infoStyle);
		
		// 在单独的线程中运行脚本，避免阻塞UI
		new Thread(() -> {
			try {
				// 获取当前程序
				DomainObject domainObject = plugin.getCurrentProgram();
				if (domainObject == null) {
					SwingUtilities.invokeLater(() -> {
						printToConsole("错误: 没有打开的程序\n", errorStyle);
					});
					return;
				}
				
				// 查找并运行脚本
				List<GhidraScript> scripts = GhidraScriptUtil.getScripts(plugin.getTool());
				GhidraScript targetScript = null;
				
				for (GhidraScript script : scripts) {
					if (script.getClass().getSimpleName().equals(scriptName)) {
						targetScript = script;
						break;
					}
				}
				
				if (targetScript == null) {
					SwingUtilities.invokeLater(() -> {
						printToConsole("错误: 未找到脚本 '" + scriptName + "'\n", errorStyle);
					});
					return;
				}
				
				// 运行脚本
				ScriptManager scriptManager = new ScriptManager();
				scriptManager.runScript(targetScript, plugin.getTool(), domainObject, null, null);
				
				SwingUtilities.invokeLater(() -> {
					printToConsole("脚本 " + scriptName + " 已执行完成\n", infoStyle);
				});
			} catch (Exception e) {
				SwingUtilities.invokeLater(() -> {
					printToConsole("运行脚本时出错: " + e.getMessage() + "\n", errorStyle);
				});
				Msg.error(this, "运行脚本时出错", e);
			}
		}).start();
	}
	
	private void sendToLLM(String message) {
		printToConsole("正在与LLM通信...\n", infoStyle);
		
		// 在单独的线程中发送请求，避免阻塞UI
		new Thread(() -> {
			try {
				String response = sendStreamingRequest(message);
				SwingUtilities.invokeLater(() -> {
					printToConsole(response + "\n\n", llmStyle);
				});
			} catch (Exception e) {
				SwingUtilities.invokeLater(() -> {
					printToConsole("与LLM通信时出错: " + e.getMessage() + "\n", errorStyle);
				});
				Msg.error(this, "与LLM通信时出错", e);
			}
		}).start();
	}
	
	private String sendStreamingRequest(String message) throws Exception {
		// 构建流式请求JSON
		String jsonPayload = buildStreamingRequest(message);
		
		// 建立HTTP连接
		URL url = new URL(LLM_URL);
		HttpURLConnection connection = (HttpURLConnection) url.openConnection();
		
		// 设置请求头
		connection.setRequestMethod("POST");
		connection.setRequestProperty("Content-Type", "application/json");
		connection.setRequestProperty("Authorization", "Bearer " + API_KEY);
		connection.setRequestProperty("Accept", "text/event-stream");
		connection.setDoOutput(true);
		connection.setDoInput(true);
		
		// 发送请求
		try (OutputStream os = connection.getOutputStream()) {
			byte[] input = jsonPayload.getBytes(StandardCharsets.UTF_8);
			os.write(input, 0, input.length);
		}
		
		StringBuilder fullResponse = new StringBuilder();
		
		int responseCode = connection.getResponseCode();
		if (responseCode != 200) {
			connection.disconnect();
			return "LLM API调用失败，HTTP状态码: " + responseCode;
		}
		
		// 读取流式响应
		try (BufferedReader reader = new BufferedReader(
				new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
			
			String line;
			while ((line = reader.readLine()) != null) {
				// 处理SSE格式的数据
				if (line.startsWith("data: ")) {
					String jsonData = line.substring(6);
					
					// 检查是否是结束标记
					if (jsonData.trim().equals("[DONE]")) {
						break;
					}
					
					try {
						// 简单解析JSON数据，提取content字段
						String content = extractContentFromJSON(jsonData);
						if (content != null && !content.isEmpty()) {
							fullResponse.append(content);
						}
					} catch (Exception e) {
						// 忽略解析错误，继续处理下一行
					}
				}
			}
		}
		
		connection.disconnect();
		return fullResponse.toString();
	}
	
	private String buildStreamingRequest(String message) {
		StringBuilder json = new StringBuilder();
		json.append("{");
		json.append("\"model\": \"").append(MODEL_NAME).append("\",");
		json.append("\"max_tokens\": 1024,");
		json.append("\"temperature\": 0.7,");
		json.append("\"top_p\": 1.00,");
		json.append("\"frequency_penalty\": 0.00,");
		json.append("\"presence_penalty\": 0.00,");
		json.append("\"stream\": true,");  // 启用流式输出
		json.append("\"messages\": [{");
		json.append("\"role\": \"user\",");
		json.append("\"content\": ").append(escapeJsonString(message));
		json.append("}]");
		json.append("}");
		return json.toString();
	}
	
	private String extractContentFromJSON(String jsonData) {
		try {
			// 查找 "content" 字段
			int contentIndex = jsonData.indexOf("\"content\":\"");
			if (contentIndex != -1) {
				int startIndex = contentIndex + 11; // "content":" 的长度
				int endIndex = findMatchingQuote(jsonData, startIndex);
				if (endIndex != -1) {
					String content = jsonData.substring(startIndex, endIndex);
					// 处理转义字符
					return content.replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\");
				}
			}
		} catch (Exception e) {
			// 忽略解析错误
		}
		return null;
	}
	
	private int findMatchingQuote(String str, int startIndex) {
		for (int i = startIndex; i < str.length(); i++) {
			if (str.charAt(i) == '"') {
				// 检查是否是转义的引号
				if (i > 0 && str.charAt(i - 1) != '\\') {
					return i;
				}
			}
		}
		return -1;
	}
	
	private String escapeJsonString(String str) {
		if (str == null) return "\"\"";
		
		StringBuilder sb = new StringBuilder();
		sb.append("\"");
		
		for (char c : str.toCharArray()) {
			switch (c) {
				case '"':
					sb.append("\\\"");
					break;
				case '\\':
					sb.append("\\\\");
					break;
				case '\n':
					sb.append("\\n");
					break;
				case '\r':
					sb.append("\\r");
					break;
				case '\t':
					sb.append("\\t");
					break;
				default:
					sb.append(c);
			}
		}
		
		sb.append("\"");
		return sb.toString();
	}
	
	private void printToConsole(String text, Style style) {
		try {
			consoleDoc.insertString(consoleDoc.getLength(), text, style);
			// 自动滚动到底部
			consoleTextPane.setCaretPosition(consoleDoc.getLength());
		} catch (BadLocationException e) {
			Msg.error(this, "无法在控制台中插入文本", e);
		}
	}
	
	private void clearConsole() {
		try {
			consoleDoc.remove(0, consoleDoc.getLength());
		} catch (BadLocationException e) {
			Msg.error(this, "无法清空控制台", e);
		}
	}

	@Override
	public JComponent getComponent() {
		return panel;
	}
}