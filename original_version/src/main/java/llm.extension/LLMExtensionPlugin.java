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
		openLLMConsoleAction.setToolBarData(new ToolBarData(Icons.HELP_ICON, "LLM"));
		openLLMConsoleAction.setEnabled(true);
		openLLMConsoleAction.markHelpUnnecessary();
		tool.addAction(openLLMConsoleAction);
		
		Msg.info(this, "LLM Extension loaded successfully");
	}
	
	public LLMConsoleProvider getConsoleProvider() {
		return consoleProvider;
	}
}