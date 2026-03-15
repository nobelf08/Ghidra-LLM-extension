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

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.cert.X509Certificate;
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.Style;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import docking.ComponentProvider;
import ghidra.app.decompiler.DecompInterface;
import ghidra.app.decompiler.DecompileResults;
import ghidra.app.script.GhidraScript;
import ghidra.app.script.GhidraScriptManager;
import ghidra.app.script.GhidraScriptProvider;
import ghidra.framework.plugintool.Plugin;
import ghidra.program.model.address.Address;
import ghidra.program.model.address.AddressSetView;
import ghidra.program.model.listing.Function;
import ghidra.program.model.listing.FunctionIterator;
import ghidra.program.model.listing.Instruction;
import ghidra.program.model.listing.InstructionIterator;
import ghidra.program.model.listing.Listing;
import ghidra.program.model.listing.Program;
import ghidra.util.Msg;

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
	private Style streamingStyle;
	
	private Program currentProgram;

	public LLMConsoleProvider(Plugin plugin, String owner) {
		super(plugin.getTool(), "LLM Console", owner);
		this.plugin = (LLMExtensionPlugin) plugin;
		buildPanel();
		createStyles();
		
		// 只有在样式创建成功后才打印欢迎信息
		if (infoStyle != null) {
			printToConsole("欢迎使用 Ghidra LLM 控制台!\n", infoStyle);
			printToConsole("输入 '/help' 查看可用命令\n", infoStyle);
			printToConsole("输入 '/list' 查看可用的Ghidra脚本\n", infoStyle);
			printToConsole("输入 '/run <script_name>' 运行指定的Ghidra脚本\n", infoStyle);
			printToConsole("直接输入消息与LLM对话\n\n", infoStyle);
		} else {
			// 如果样式创建失败，使用默认方式输出
			consoleTextPane.setText("欢迎使用 Ghidra LLM 控制台!\n" +
								  "输入 '/help' 查看可用命令\n" +
								  "输入 '/list' 查看可用的Ghidra脚本\n" +
								  "输入 '/run <script_name>' 运行指定的Ghidra脚本\n" +
								  "直接输入消息与LLM对话\n\n");
		}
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
		
		streamingStyle = consoleDoc.addStyle("Streaming", null);
		StyleConstants.setForeground(streamingStyle, new Color(0, 100, 0)); // 更深的绿色
		StyleConstants.setItalic(streamingStyle, true);
		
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
			printToConsole("  /list - 了解Ghidra脚本功能\n", infoStyle);
			printToConsole("  /run-script <script_name> - 获取运行指定脚本的指导\n", infoStyle);
			printToConsole("  /script-help <script_name> - 获取脚本详细信息\n", infoStyle);
			printToConsole("  /clear - 清空控制台\n", infoStyle);
			printToConsole("  /analyze-function <function_name> - 分析指定函数\n", infoStyle);
			printToConsole("  直接输入消息与LLM对话\n\n", infoStyle);
		} else if (command.equals("/list")) {
			listAvailableScripts();
		} else if (command.equals("/clear")) {
			clearConsole();
		} else if (command.startsWith("/run-script ")) {
			String scriptName = command.substring(12).trim();
			if (!scriptName.isEmpty()) {
				runGhidraScript(scriptName);
			} else {
				printToConsole("错误: 请指定要运行的脚本名称\n", errorStyle);
			}
		} else if (command.startsWith("/script-help ")) {
			String scriptName = command.substring(13).trim();
			if (!scriptName.isEmpty()) {
				scriptHelp(scriptName);
			} else {
				printToConsole("错误: 请指定需要帮助的脚本名称\n", errorStyle);
			}
		} else if (command.startsWith("/analyze-function ")) {
			String functionName = command.substring(18).trim();
			if (!functionName.isEmpty()) {
				analyzeFunction(functionName);
			} else {
				printToConsole("错误: 请指定要分析的函数名称\n", errorStyle);
			}
		} else {
			printToConsole("未知命令: " + command + "\n", errorStyle);
			printToConsole("输入 '/help' 查看可用命令\n", infoStyle);
		}
	}
	
	private void analyzeFunction(String functionName) {
		printToConsole("正在分析函数: " + functionName + "\n", infoStyle);
		
		new Thread(() -> {
			try {
				String functionInfo = getFunctionInfo(functionName);
				String analysisPrompt = "请分析以下函数的代码并提供安全问题和优化建议:\n\n" + functionInfo;
				
				// 使用AtomicInteger来解决Lambda表达式中的变量问题
				AtomicInteger insertionPoint = new AtomicInteger(consoleDoc.getLength());
				sendStreamingRequest(analysisPrompt, insertionPoint);
			} catch (Exception e) {
				SwingUtilities.invokeLater(() -> {
					printToConsole("分析函数时出错: " + e.getMessage() + "\n", errorStyle);
				});
			}
		}).start();
	}
	
	private void listAvailableScripts() {
		printToConsole("Ghidra脚本功能说明:\n", infoStyle);
		printToConsole("Ghidra包含许多内置脚本，可用于各种分析任务。\n", normalStyle);
		printToConsole("您可以通过以下方式使用脚本：\n", normalStyle);
		printToConsole("1. 在Ghidra的Script Manager中查看所有可用脚本\n", normalStyle);
		printToConsole("2. 使用'/run-script <script_name>'命令运行脚本\n", normalStyle);
		printToConsole("3. 使用'/script-help <script_name>'获取脚本详细信息\n\n", normalStyle);
		
		printToConsole("常用脚本类别:\n", infoStyle);
		printToConsole("  - 分析脚本 (Analysis): 进行各种代码分析\n", normalStyle);
		printToConsole("  - 导出脚本 (Export): 导出数据和报告\n", normalStyle);
		printToConsole("  - 搜索脚本 (Search): 在程序中搜索特定模式\n", normalStyle);
		printToConsole("  - 实用工具脚本 (Utility): 各种实用工具\n\n", normalStyle);
		
		printToConsole("示例:\n", infoStyle);
		printToConsole("  /run-script ExampleScript.java\n", normalStyle);
		printToConsole("  /script-help ExampleScript.java\n\n", normalStyle);
	}
	
	private void runGhidraScript(String scriptName) {
		printToConsole("正在尝试运行脚本: " + scriptName + "\n", infoStyle);
		
		// 在单独的线程中执行脚本，避免阻塞UI
		new Thread(() -> {
			try {
				// 获取Ghidra脚本管理器
				ghidra.app.script.GhidraScriptManager scriptManager = 
					new ghidra.app.script.GhidraScriptManager(plugin.getTool());
				
				// 查找脚本
				ghidra.app.script.GhidraScriptProvider provider = 
					scriptManager.getScriptProvider(scriptName);
				
				if (provider == null) {
					SwingUtilities.invokeLater(() -> {
						printToConsole("错误: 未找到脚本 '" + scriptName + "'\n", errorStyle);
					});
					return;
				}
				
				// 创建脚本实例
				ghidra.app.script.GhidraScript script = provider.getScriptInstance(null);
				
				if (script == null) {
					SwingUtilities.invokeLater(() -> {
						printToConsole("错误: 无法创建脚本实例 '" + scriptName + "'\n", errorStyle);
					});
					return;
				}
				
				// 设置脚本上下文
				script.set(tool, plugin.getCurrentProgram(), plugin.getCurrentLocation(), 
						  plugin.getCurrentSelection(), plugin.getCurrentHighlight());
				
				// 执行脚本
				SwingUtilities.invokeLater(() -> {
					printToConsole("正在执行脚本: " + scriptName + "\n", infoStyle);
				});
				
				script.execute();
				
				SwingUtilities.invokeLater(() -> {
					printToConsole("脚本执行完成: " + scriptName + "\n", infoStyle);
				});
				
			} catch (Exception e) {
				String errorMsg = e.getMessage();
				if (errorMsg == null) {
					errorMsg = e.getClass().getSimpleName();
				}
				SwingUtilities.invokeLater(() -> {
					printToConsole("执行脚本时出错: " + errorMsg + "\n", errorStyle);
					printToConsole("堆栈跟踪信息已记录到Ghidra日志\n", errorStyle);
				});
				Msg.error(this, "执行脚本时出错: " + scriptName, e);
			}
		}).start();
	}

	public void scriptHelp(String scriptName) {
		final String helpPrompt = "用户请求关于Ghidra脚本的帮助: " + scriptName + "\n\n" +
			"请提供此脚本的详细信息，包括:\n" +
			"1. 脚本功能和用途\n" +
			"2. 输入参数和配置选项\n" +
			"3. 输出和效果\n" +
			"4. 使用示例\n" +
			"5. 注意事项和限制\n\n" +
			"如果这是标准Ghidra脚本，请提供准确信息。如果是未知脚本，请给出一般性建议。";
		
		printToConsole("正在获取关于脚本 " + scriptName + " 的帮助信息...\n", infoStyle);
		
		// 在单独的线程中发送请求，避免阻塞UI
		new Thread(() -> {
			try {
				// 使用AtomicInteger来解决Lambda表达式中的变量问题
				AtomicInteger insertionPoint = new AtomicInteger(consoleDoc.getLength());
				sendStreamingRequest(helpPrompt, insertionPoint);
			} catch (Exception e) {
				SwingUtilities.invokeLater(() -> {
					printToConsole("获取脚本帮助时出错: " + e.getMessage() + "\n", errorStyle);
				});
				Msg.error(this, "获取脚本帮助时出错", e);
			}
		}).start();
	}
	
	private void sendToLLM(String message) {
		printToConsole("正在与LLM通信...\n", infoStyle);
		
		// 在单独的线程中发送请求，避免阻塞UI
		new Thread(() -> {
			try {
				// 使用AtomicInteger来解决Lambda表达式中的变量问题
				AtomicInteger insertionPoint = new AtomicInteger(consoleDoc.getLength());
				sendStreamingRequest(message, insertionPoint);
			} catch (Exception e) {
				SwingUtilities.invokeLater(() -> {
					printToConsole("与LLM通信时出错: " + e.getMessage() + "\n", errorStyle);
				});
				Msg.error(this, "与LLM通信时出错", e);
			}
		}).start();
	}
	
	private void configureSSLContext(HttpsURLConnection connection) {
		try {
			// 创建一个信任所有证书的TrustManager
			TrustManager[] trustAllCerts = new TrustManager[] {
				new X509TrustManager() {
					public X509Certificate[] getAcceptedIssuers() {
						return null;
					}
					public void checkClientTrusted(X509Certificate[] certs, String authType) {
					}
					public void checkServerTrusted(X509Certificate[] certs, String authType) {
					}
				}
			};
			
			// 安装所有信任的TrustManager
			SSLContext sc = SSLContext.getInstance("SSL");
			sc.init(null, trustAllCerts, new java.security.SecureRandom());
			connection.setSSLSocketFactory(sc.getSocketFactory());
			
			// 创建所有主机都认证通过的HostnameVerifier
			HostnameVerifier allHostsValid = (hostname, session) -> true;
			
			// 安装HostnameVerifier
			connection.setHostnameVerifier(allHostsValid);
		} catch (Exception e) {
			Msg.error(this, "配置SSL上下文时出错", e);
		}
	}

	private void sendStreamingRequest(String message, AtomicInteger insertionPoint) throws Exception {
		// 如果有当前程序，获取程序信息并添加到消息中
		String enhancedMessage = message;
		if (plugin.getCurrentProgram() != null) {
			String programInfo = getCurrentProgramInfo();
			enhancedMessage = "当前程序信息:\n" + programInfo + "\n\n用户问题: " + message;
		}
		
		// 构建流式请求JSON
		String jsonPayload = buildStreamingRequest(enhancedMessage);
		
		// 建立HTTP连接
		URL url = new URL(LLM_URL);
		HttpURLConnection connection = (HttpURLConnection) url.openConnection();
		
		// 如果是HTTPS连接，配置SSL上下文以避免握手问题
		if (connection instanceof HttpsURLConnection) {
			configureSSLContext((HttpsURLConnection) connection);
		}
		
		// 设置请求头
		connection.setRequestMethod("POST");
		connection.setRequestProperty("Content-Type", "application/json");
		connection.setRequestProperty("Authorization", "Bearer " + API_KEY);
		connection.setRequestProperty("Accept", "text/event-stream");
		connection.setDoOutput(true);
		connection.setDoInput(true);
		connection.setReadTimeout(30000); // 30秒读取超时
		
		// 发送请求
		try (OutputStream os = connection.getOutputStream()) {
			byte[] input = jsonPayload.getBytes(StandardCharsets.UTF_8);
			os.write(input, 0, input.length);
		}
		
		int responseCode = connection.getResponseCode();
		if (responseCode != 200) {
			connection.disconnect();
			String errorMsg = "LLM API调用失败，HTTP状态码: " + responseCode;
			SwingUtilities.invokeLater(() -> {
				printToConsole(errorMsg + "\n", errorStyle);
			});
			return;
		}
		
		// 读取流式响应
		try (BufferedReader reader = new BufferedReader(
				new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
			
			String line;
			StringBuilder responseBuffer = new StringBuilder();
			
			// 在EDT中初始化流式输出位置
			SwingUtilities.invokeLater(() -> {
				try {
					consoleDoc.insertString(insertionPoint.get(), "", streamingStyle);
				} catch (BadLocationException e) {
					Msg.error(this, "无法插入流式输出位置标记", e);
				}
			});
			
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
							responseBuffer.append(content);
							
							// 实时更新UI
							final String contentToUpdate = content;
							SwingUtilities.invokeLater(() -> {
								try {
									consoleDoc.insertString(insertionPoint.get(), contentToUpdate, streamingStyle);
									insertionPoint.addAndGet(contentToUpdate.length());
									// 自动滚动到底部
									consoleTextPane.setCaretPosition(consoleDoc.getLength());
								} catch (BadLocationException e) {
									Msg.error(this, "无法在控制台中插入流式文本", e);
								}
							});
						}
					} catch (Exception e) {
						// 忽略解析错误，继续处理下一行
					}
				}
			}
			
			// 流式输出完成后，添加换行和空行
			SwingUtilities.invokeLater(() -> {
				try {
					consoleDoc.insertString(consoleDoc.getLength(), "\n\n", llmStyle);
					// 自动滚动到底部
					consoleTextPane.setCaretPosition(consoleDoc.getLength());
				} catch (BadLocationException e) {
					Msg.error(this, "无法在控制台中插入结束换行", e);
				}
			});
		}
		
		connection.disconnect();
	}
	
	private String getCurrentProgramInfo() {
		Program program = plugin.getCurrentProgram();
		if (program == null) {
			return "当前没有加载程序";
		}
		
		StringBuilder info = new StringBuilder();
		info.append("程序名称: ").append(program.getName()).append("\n");
		info.append("程序路径: ").append(program.getExecutablePath()).append("\n");
		info.append("程序大小: ").append(program.getMinAddress().toString()).append(" - ")
			.append(program.getMaxAddress().toString()).append("\n");
		
		// 获取函数信息
		FunctionIterator functions = program.getFunctionManager().getFunctions(true);
		info.append("函数数量: ").append(program.getFunctionManager().getFunctionCount()).append("\n");
		
		// 显示前几个函数作为示例
		int count = 0;
		for (Function function : functions) {
			if (count >= 5) {
				info.append("  ... 还有更多函数\n");
				break;
			}
			info.append("  函数: ").append(function.getName())
				.append(" (地址: ").append(function.getEntryPoint().toString()).append(")\n");
			count++;
		}
		
		return info.toString();
	}
	
	private String getFunctionInfo(String functionName) {
		Program program = plugin.getCurrentProgram();
		if (program == null) {
			return "当前没有加载程序";
		}
		
		// 查找指定名称的函数
		Function targetFunction = null;
		FunctionIterator functions = program.getFunctionManager().getFunctions(true);
		
		// 首先尝试直接匹配函数名称
		for (Function function : functions) {
			if (function.getName().equals(functionName)) {
				targetFunction = function;
				break;
			}
		}
		
		// 如果没有找到，尝试通过地址查找
		if (targetFunction == null) {
			try {
				// 处理地址格式，例如 "<1000070c>" 或 "1000070c"
				String addressStr = functionName.replace("<", "").replace(">", "");
				Address address = program.getAddressFactory().getAddress(addressStr);
				if (address != null) {
					targetFunction = program.getFunctionManager().getFunctionAt(address);
				}
			} catch (Exception e) {
				// 地址解析失败，继续尝试其他方法
			}
		}
		
		// 如果仍然没有找到，尝试匹配函数名称的其他变体
		if (targetFunction == null) {
			FunctionIterator allFunctions = program.getFunctionManager().getFunctions(true);
			for (Function function : allFunctions) {
				// 检查是否匹配FUN_前缀的函数名称
				if (function.getName().startsWith("FUN_" + functionName.replace("<", "").replace(">", "")) ||
				    function.getName().equals("FUN_" + functionName.replace("<", "").replace(">", ""))) {
					targetFunction = function;
					break;
				}
			}
		}
		
		if (targetFunction == null) {
			return "未找到名为 '" + functionName + "' 的函数";
		}
		
		// 获取函数的详细信息
		StringBuilder info = new StringBuilder();
		info.append("函数名称: ").append(targetFunction.getName()).append("\n");
		info.append("函数地址: ").append(targetFunction.getEntryPoint().toString()).append("\n");
		info.append("函数大小: ").append(targetFunction.getBody().getNumAddresses()).append(" 字节\n");
		
		try {
			// 尝试反编译函数
			DecompInterface decompInterface = new DecompInterface();
			decompInterface.openProgram(program);
			DecompileResults decompileResults = decompInterface.decompileFunction(targetFunction, 60, null);
			
			if (decompileResults != null && decompileResults.getCCodeMarkup() != null) {
				info.append("\n反编译代码:\n");
				info.append(decompileResults.getCCodeMarkup().toString()).append("\n");
			} else {
				info.append("\n无法反编译函数或超时\n");
				
				// 获取汇编代码作为备选
				info.append("\n汇编代码:\n");
				appendAssemblyCode(info, targetFunction, program);
			}
			
			// 关闭程序并释放资源
			decompInterface.closeProgram();
			decompInterface.dispose();
		} catch (Exception e) {
			info.append("\n反编译过程中出错: ").append(e.getMessage()).append("\n");
			
			// 即使反编译出错，也尝试获取汇编代码
			info.append("\n汇编代码:\n");
			appendAssemblyCode(info, targetFunction, program);
		}
		
		return info.toString();
	}
	
	private void appendAssemblyCode(StringBuilder info, Function function, Program program) {
		try {
			AddressSetView functionAddresses = function.getBody();
			if (functionAddresses != null) {
				// 遍历函数地址获取指令
				Listing listing = program.getListing();
				InstructionIterator instructionIterator = listing.getInstructions(functionAddresses, true);
				
				while (instructionIterator.hasNext()) {
					Instruction instruction = instructionIterator.next();
					if (instruction != null) {
						info.append(instruction.getAddress().toString())
							.append(": ")
							.append(instruction.toString())
							.append("\n");
					}
				}
			} else {
				info.append("  无法获取函数的汇编代码\n");
			}
		} catch (Exception e) {
			info.append("  获取汇编代码时出错: ").append(e.getMessage()).append("\n");
		}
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
		int start = jsonData.indexOf("\"content\":\"") + 11;
		if (start == -1) return null;
		int end = jsonData.indexOf("\"", start);
		if (end == -1) return null;
		String content = jsonData.substring(start, end);
		return content.replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\");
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
