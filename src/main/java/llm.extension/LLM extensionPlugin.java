package com.example.ghidra.llm;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

import javax.swing.*;

import docking.ComponentProvider;
import docking.action.DockingAction;
import ghidra.app.plugin.PluginCategoryNames;
import ghidra.framework.plugintool.util.PluginStatus;
import ghidra.util.HelpLocation;
import ghidra.util.Msg;
import resources.Icons;

class LLMConsoleProvider extends ComponentProvider {
    
    private JPanel mainPanel;
    private JTextArea consoleOutput;
    private JTextField commandInput;
    private DockingAction sendCommandAction;
    
    public LLMConsoleProvider(LLMExtensionPlugin plugin, String owner) {
        super(plugin.getTool(), "LLM Console", owner);
        
        createActions();
        createComponents();
        
        // 设置帮助信息（可选）
        setHelpLocation(new HelpLocation("LLMExtension", "llm_console"));
    }
    
    private void createComponents() {
        mainPanel = new JPanel(new BorderLayout());
        
        // 控制台输出区域
        consoleOutput = new JTextArea();
        consoleOutput.setEditable(false);
        JScrollPane scrollPane = new JScrollPane(consoleOutput);
        
        // 命令输入区域
        JPanel inputPanel = new JPanel(new BorderLayout());
        commandInput = new JTextField();
        inputPanel.add(commandInput, BorderLayout.CENTER);
        inputPanel.add(new JButton(sendCommandAction), BorderLayout.EAST);
        
        // 组合所有组件
        mainPanel.add(scrollPane, BorderLayout.CENTER);
        mainPanel.add(inputPanel, BorderLayout.SOUTH);
        
        // 设置默认可见性
        setVisible(false);
    }
    
    private void createActions() {
        // 创建发送命令的动作
        sendCommandAction = new DockingAction("Send LLM Command", getOwner()) {
            @Override
            public void actionPerformed(ActionContext context) {
                String command = commandInput.getText();
                if (command != null && !command.trim().isEmpty()) {
                    appendToConsole("User: " + command);
                    // 这里可以添加实际的LLM交互逻辑
                    appendToConsole("LLM: 模拟响应 - " + command.toUpperCase());
                    commandInput.setText("");
                }
            }
        };
        
        // 设置动作的图标等信息
        sendCommandAction.setToolBarData(new ToolBarData(Icons.SEND_ICON, "LLM"));
        sendCommandAction.setEnabled(true);
        sendCommandAction.markHelpUnnecessary();
        
        // 添加动作到工具
        dockingTool.addLocalAction(this, sendCommandAction);
    }
    
    private void appendToConsole(String message) {
        consoleOutput.append(message + "\n");
        // 自动滚动到底部
        consoleOutput.setCaretPosition(consoleOutput.getDocument().getLength());
    }
    
    @Override
    public JComponent getComponent() {
        return mainPanel;
    }
}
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
package com.example.ghidra.llm;

import java.awt.BorderLayout;

import javax.swing.*;

import docking.ActionContext;
import docking.ComponentProvider;
import docking.action.DockingAction;
import docking.action.MenuData;
import docking.action.ToolBarData;
import ghidra.app.CorePluginPackage;
import ghidra.app.plugin.PluginCategoryNames;
import ghidra.app.plugin.ProgramPlugin;
import ghidra.framework.plugintool.*;
import ghidra.framework.plugintool.util.PluginStatus;
import ghidra.util.Msg;
import resources.Icons;

/**
 * Ghidra LLM Extension - 在Ghidra中集成LLM控制台
 */
//@formatter:off
@PluginInfo(
	status = PluginStatus.STABLE,
	packageName = CorePluginPackage.NAME,
	category = PluginCategoryNames.ANALYSIS,
	shortDescription = "LLM Extension for Ghidra",
	description = "允许在Ghidra中与LLM交互并分析二进制代码"
)
//@formatter:on
public class LLMExtensionPlugin extends ProgramPlugin {

	private DockingAction openLLMConsoleAction;
	private LLMConsoleProvider consoleProvider;

	/**
	 * Plugin constructor.
	 * 
	 * @param tool The plugin tool that this plugin is added to.
	 */
	public LLMExtensionPlugin(PluginTool tool) {
		super(tool);
	}

	/**
	 * Gets the console provider instance.
	 * 
	 * @return The LLMConsoleProvider instance
	 */
	public LLMConsoleProvider getConsoleProvider() {
		return consoleProvider;
	}

	@Override
	public void init() {
		super.init();

		// 创建控制台provider
		consoleProvider = new LLMConsoleProvider(this, getName());
		
		// 创建打开LLM控制台的操作
		openLLMConsoleAction = new DockingAction("Open LLM Console", getName()) {
			@Override
			public void actionPerformed(ActionContext context) {
				consoleProvider.setVisible(true);
				Msg.info(this, "LLM Console opened");
			}
		};
		
		openLLMConsoleAction.setMenuBarData(new MenuData(new String[] { "Tools", "LLM Analyzer" }, null, "LLM"));
		openLLMConsoleAction.setToolBarData(new ToolBarData(Icons.MESSAGE_ICON, "LLM"));
		openLLMConsoleAction.setEnabled(true);
		openLLMConsoleAction.markHelpUnnecessary();
		tool.addAction(openLLMConsoleAction);
		
		Msg.info(this, "LLM Extension loaded successfully");
	}
	
	public LLMConsoleProvider getConsoleProvider() {
		return consoleProvider;
	}
}
