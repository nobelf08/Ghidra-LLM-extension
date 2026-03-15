# Ghidra LLM Extension

`Ghidra LLM Extension` is a Ghidra plugin that adds an in-tool LLM console for binary analysis workflows. It lets you chat with an external language model from inside Ghidra, enrich prompts with the currently opened program, ask for script guidance, run Ghidra scripts, and request function-level analysis without leaving the reverse-engineering context.

## Features

- Adds an `LLM Analyzer` entry under `Tools` in Ghidra
- Opens a dedicated LLM console inside the Ghidra UI
- Supports direct prompt-based interaction with a remote LLM endpoint
- Includes streaming responses in the console
- Adds helper commands for script discovery and script help
- Runs Ghidra scripts from the console
- Builds analysis prompts from the current program and selected function context

## Installation

1. Build or locate the extension ZIP for this project.
2. In Ghidra, open `File -> Install Extensions...`.
3. Click `+` and select the extension ZIP.
4. Restart Ghidra after installation.

## Usage

1. Open a program in Ghidra Code Browser.
2. Open `Tools -> LLM Analyzer`.
3. Use the console to chat with the model or run commands.

Available commands:

- `/help` shows the available commands
- `/list` shows script-related guidance
- `/run-script <script_name>` runs a Ghidra script
- `/script-help <script_name>` asks the LLM for script usage details
- `/analyze-function <function_name>` sends function context to the LLM for analysis
- `/clear` clears the console output

## Build

This project uses the standard Ghidra extension Gradle layout.

Before building, set `GHIDRA_INSTALL_DIR` to your local Ghidra installation path, then run:

```bash
gradle buildExtension
```

## Notes

- The current implementation is centered on the plugin console and LLM-assisted analysis workflow.
- Some generated extension template classes are still present in the repository, but they are not the core user-facing functionality of this project.

## License

Apache License 2.0
