# Ghidra LLM Extension

LLM Extension for Ghidra

## Features

- 在Ghidra中集成LLM控制台
- 与大型语言模型进行交互以分析二进制代码
- 调用现有的Ghidra脚本进行分析
- 用户友好的控制台界面

## Installation

1. 在Ghidra中，转到"File" -> "Install Extensions..."
2. 点击"+"按钮添加扩展
3. 选择此扩展的ZIP文件
4. 重启Ghidra

## Usage

1. 打开程序到Code Browser
2. 转到"Tools" -> "LLM Analyzer"或点击工具栏中的消息图标
3. 在LLM控制台中，您可以：
   - 直接输入消息与LLM对话
   - 使用命令与LLM交互：
     - `/help` - 显示帮助信息
     - `/list` - 列出所有可用的Ghidra脚本
     - `/run <script_name>` - 运行指定的Ghidra脚本
     - `/clear` - 清空控制台

## License

Apache License, Version 2.0