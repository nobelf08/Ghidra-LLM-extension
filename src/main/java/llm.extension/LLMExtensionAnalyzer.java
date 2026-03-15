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

import ghidra.app.services.AbstractAnalyzer;
import ghidra.app.services.AnalyzerType;
import ghidra.app.util.importer.MessageLog;
import ghidra.framework.options.Options;
import ghidra.program.model.address.AddressSetView;
import ghidra.program.model.listing.Program;
import ghidra.util.exception.CancelledException;
import ghidra.util.task.TaskMonitor;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * LLM Extension Analyzer - 使用LLM分析程序代码并提供见解
 */
public class LLMExtensionAnalyzer extends AbstractAnalyzer {
	
	private static final String LLM_URL = "https://integrate.api.nvidia.com/v1/chat/completions";
	private static final String API_KEY = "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";
	private static final String MODEL_NAME = "qwen/qwen2.5-coder-32b-instruct";
	
	private Options options;

	public LLMExtensionAnalyzer() {
		super("LLM Code Analyzer", "使用大型语言模型分析程序代码并提供安全和优化建议", AnalyzerType.BYTE_ANALYZER);
	}

	@Override
	public boolean getDefaultEnablement(Program program) {
		// 默认启用此分析器
		return true;
	}

	@Override
	public boolean canAnalyze(Program program) {
		// 可以分析任何程序
		return true;
	}

	@Override
	public void registerOptions(Options options, Program program) {
		// 注册自定义选项
		this.options = options;
		options.registerOption("启用LLM代码分析", true, null, "使用LLM分析代码以查找潜在问题和优化点");
	}

	@Override
	public boolean added(Program program, AddressSetView set, TaskMonitor monitor, MessageLog log)
			throws CancelledException {
		
		// 检查是否启用了LLM分析
		if (options != null) {
			boolean isEnabled = options.getBoolean("启用LLM代码分析", true);
			if (!isEnabled) {
				return false;
			}
		}
		
		try {
			monitor.setMessage("正在使用LLM分析程序代码...");
			
			// 收集程序信息
			String programInfo = collectProgramInfo(program, monitor);
			
			if (monitor.isCancelled()) {
				return false;
			}
			
			// 发送请求到LLM
			String analysisResult = sendToLLM(programInfo, monitor);
			
			if (monitor.isCancelled()) {
				return false;
			}
			
			// 将分析结果记录到日志
			log.appendMsg("LLM代码分析结果:");
			log.appendMsg(analysisResult);
			
			return true;
		} catch (Exception e) {
			log.appendException(e);
			return false;
		}
	}
	
	private String collectProgramInfo(Program program, TaskMonitor monitor) {
		StringBuilder info = new StringBuilder();
		info.append("程序分析报告\n");
		info.append("============\n\n");
		
		info.append("程序名称: ").append(program.getName()).append("\n");
		info.append("程序文件: ").append(program.getExecutablePath()).append("\n");
		info.append("处理器: ").append(program.getLanguage().getProcessor().toString()).append("\n");
		info.append("函数数量: ").append(program.getFunctionManager().getFunctionCount()).append("\n\n");
		
		// 添加更多程序信息
		info.append("请基于以上程序信息分析可能存在的安全问题、漏洞或优化点。\n");
		info.append("特别关注常见的二进制漏洞模式，如缓冲区溢出、不安全的函数使用等。\n");
		
		return info.toString();
	}
	
	private String sendToLLM(String programInfo, TaskMonitor monitor) throws Exception {
		monitor.setMessage("正在与LLM通信...");
		
		// 构建JSON请求
		String jsonPayload = buildLLMRequest(programInfo);
		
		// 建立HTTP连接
		URL url = new URL(LLM_URL);
		HttpURLConnection connection = (HttpURLConnection) url.openConnection();
		
		try {
			// 设置请求头
			connection.setRequestMethod("POST");
			connection.setRequestProperty("Content-Type", "application/json");
			connection.setRequestProperty("Authorization", "Bearer " + API_KEY);
			connection.setDoOutput(true);
			connection.setDoInput(true);
			
			// 发送请求
			try (OutputStream os = connection.getOutputStream()) {
				byte[] input = jsonPayload.getBytes(StandardCharsets.UTF_8);
				os.write(input, 0, input.length);
			}
			
			int responseCode = connection.getResponseCode();
			if (responseCode != 200) {
				return "LLM API调用失败，HTTP状态码: " + responseCode;
			}
			
			// 读取响应
			StringBuilder response = new StringBuilder();
			try (BufferedReader reader = new BufferedReader(
					new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
				String line;
				while ((line = reader.readLine()) != null) {
					response.append(line);
				}
			}
			
			// 简单解析JSON响应（实际实现中应该使用JSON库）
			return extractContentFromResponse(response.toString());
		} finally {
			connection.disconnect();
		}
	}
	
	private String buildLLMRequest(String message) {
		StringBuilder json = new StringBuilder();
		json.append("{");
		json.append("\"model\": \"").append(MODEL_NAME).append("\",");
		json.append("\"max_tokens\": 1024,");
		json.append("\"temperature\": 0.2,"); // 使用较低的温度以获得更确定的结果
		json.append("\"messages\": [{");
		json.append("\"role\": \"user\",");
		json.append("\"content\": ").append(escapeJsonString(message));
		json.append("}]");
		json.append("}");
		return json.toString();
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
	
	private String extractContentFromResponse(String jsonResponse) {
		// 简单提取content字段（实际实现中应该使用JSON库）
		int start = jsonResponse.indexOf("\"content\":\"");
		if (start == -1) return jsonResponse;
		
		start += 11; // 跳过"content":"部分
		int end = jsonResponse.indexOf("\"", start);
		if (end == -1) return jsonResponse;
		
		String content = jsonResponse.substring(start, end);
		return content.replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\");
	}
}