# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

IntelliJ IDEA plugin that integrates Haskell Language Server (HLS) via LSP4IJ. Supports standard HLS, WSL2 (HLS running inside WSL), and Cabal test execution from within the IDE.

## Build Commands

```bash
./gradlew build              # Full build + tests
./gradlew test               # Run tests only
./gradlew buildPlugin        # Create distributable plugin .zip
./gradlew jacocoTestReport   # Tests + coverage (output: build/reports/jacoco/test/html)
```

There is no `./gradlew runIde` — testing requires a built plugin zip installed into a real IDE instance.

## Generated Sources

Two files are auto-generated from grammar specs — **do not edit manually**:
- `src/main/gen/` — generated from `Haskell.flex` (lexer) and `haskell.bnf` (parser)
- Regenerate via GrammarKit in IntelliJ: right-click `.flex` → Generate Lexer, right-click `.bnf` → Generate Parser

## Architecture

### LSP Integration (`HaskellLanguageServerFactory.kt`)
Entry point for HLS. Detects whether the project lives in a WSL path and dispatches to either `HaskellLanguageServer` (native) or `WslHaskellLanguageServer` (WSL). Registers with LSP4IJ which handles protocol lifecycle.

### WSL Support (`wsl/`)
`WslHaskellLanguageServer` wraps an HLS process launched via `wsl.exe -d <distro>` and performs bidirectional URI rewriting on every JSON-RPC message:
- **Outbound (IDE → HLS):** `file:////wsl.localhost/Ubuntu/home/...` → `file:///home/...`
- **Inbound (HLS → IDE):** `file:///home/...` → `file:////wsl.localhost/Ubuntu/home/...`
- **Hackage redirect:** Local GHC doc paths → `https://hackage.haskell.org/...`

The rewriting runs on two background threads with piped streams. `Content-Length` headers are recalculated after rewriting.

### Language/Syntax (`language/`)
Provides IDE-native (non-LSP) syntax support: file type, lexer, parser, syntax highlighter, commenter. The BNF grammar (`haskell.bnf`) targets Haskell 98. Semantic tokens from LSP supplement this at runtime.

### Settings (`settings/`)
`HaskellLspSettings` is a `PersistentStateComponent` storing `hlsPath` (overrides PATH lookup). UI wired via `HaskellLspSettingsConfigurable`.

### Cabal Run Configuration (`runconfiguration/`)
Wraps `cabal test` execution and parses output for IntelliJ's test tree. Supports HUnit/HSpec (native stdout parsing) and Tasty via `tasty-ant-xml` (XML output).

## Key Dependencies

| Dependency | Version | Purpose |
|---|---|---|
| IntelliJ Platform | `ideaIC-2025.1` | Plugin SDK |
| LSP4IJ | `0.13.0` | LSP protocol adapter |
| GrammarKit | `2022.3.2.2` | Lexer/parser generation |
| Kotlin | `2.3.20` | Implementation language |
| JDK | 25 toolchain / 17 target | Build toolchain and JVM target |

## Notes

- The `evaluation/` package is currently unused/empty.
- `CreateHaskellFileAction.kt` exists but is commented out in `plugin.xml`.
- WSL path detection looks for `\\wsl.localhost\` or `//wsl.localhost/` prefixes in the project base path.
