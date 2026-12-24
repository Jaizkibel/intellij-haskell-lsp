# Haskell LSP
Haskell LSP is a plugin that provides Haskell language support for IntelliJ IDEA

It uses the Haskell Language Server to provide features like code completion, go to definition, and more.

![Screenshot](assets/screenshot.png)

## Debugging

The plugin integrates the [Haskell Debugger](https://well-typed.github.io/haskell-debugger/) (`hdb`) via LSP4IJ's Debug Adapter Protocol support, giving you breakpoints, stepping, variable inspection, and program output in the IDE debugger UI.

### Prerequisites

- `hdb` installed and on `PATH` (or set its path in **Settings → Tools → Haskell LSP → Haskell Debugger (hdb) path**)
- GHC 9.14 or newer matching the `hdb` build, available in the project environment (direnv/Nix environments are picked up automatically)
- A project loadable by `hie-bios` (a `.cabal` file or `hie.yaml`, same as HLS). For multi-component Cabal projects where breakpoints in other components don't bind, see the `hie.yaml` `cradle: cabal: component: "all"` workaround in the [haskell-debugger README](https://github.com/well-typed/haskell-debugger/blob/master/README.md)

### Starting a debug session

| Method | How |
|---|---|
| Gutter icon on `main` | Click the ▶ icon next to `main :: IO ()` in your entry file and choose the **Debug** action |
| Editor context menu | Right-click anywhere in the `.hs` file → **Debug** |
| Run configuration | **Edit Configurations…** → **+** → **Debug Adapter Protocol** → server **Haskell Debugger** |

The run configuration editor provides Haskell-specific fields:

- **Entry file** — the `.hs` file containing the entry point
- **Working directory** — project root passed to `hdb` (empty = project directory)
- **Entry point** — defaults to `main`; can be another function name
- **Entry arguments** — program arguments (with `main`, these are what `getArgs` returns)
- **Extra GHC arguments** — additional flags for the GHC session

Set breakpoints by clicking the editor gutter; they bind when the session starts. The first launch can be slow because `hdb` discovers GHC flags via `hie-bios` and loads the program interpreted; later launches reuse caches.

When stepping, the debugger highlights the exact expression reported by `hdb` within the execution line, even when several steps stop on that same line.

Note: debugging uses `hdb`'s internal interpreter, so the debuggee's stdin is not interactive (stdout/stderr still appear in the console). The gutter Debug action only appears next to a `main` definition (`main = …` or `main :: …`).

![Screenshot](assets/debugger.png)

### Running a file with runghc

Files that define `main` can also be run directly with `runghc` — it is the first option in the gutter popup next to `main`, ahead of the Cabal and debugger configurations. The **Runghc** configuration takes the script file, interpreter arguments (passed to `runghc` before the script, e.g. `-package` or `-i`), and program arguments (passed to `main` after the script).

Direct `runghc` does not automatically see your project's Cabal dependencies or source directories. To run a loose `.hs` or `.lhs` file in a project, edit its **Runghc** configuration, select **Cabal component** mode, and choose a component from the dropdown. Suggestions come from the `.cabal` files discovered using the working directory and `cabal.project`. You can also type a selector such as `mypkg:lib:mypkg` or `mypkg:exe:my-exe`. The file can import modules and dependencies visible to that component without being added to the `.cabal` file. Use a **Cabal** configuration with `run` instead if the file is already a declared executable.

Cabal component mode requires Cabal 3.12+ and a compatible GHC on macOS, Linux, or WSL (use a WSL working directory and Cabal on the distro's `PATH`). Interpreter arguments in this mode are passed to GHCi. The configured working directory tells Cabal where to start; the script itself runs from the selected component's package directory. A nonzero script exit is reported as a failed run, but Cabal may not preserve the exact exit code.

## Creating a project

The Haskell project wizard generates a Cabal project with optional Nix flake support. Enable **Generate package.yaml (hpack)** to also create a `package.yaml` compatible with [hpack](https://github.com/sol/hpack). If `hpack` is available on `PATH` (or via the project's direnv environment), it is run automatically to regenerate the `.cabal` file from `package.yaml`; otherwise the pre-generated `.cabal` is kept.

## Acknowledgements
Syntax Highlighting is loosely based around [intellij-haskell](https://github.com/rikvdkleij/intellij-haskell)'s Lexer/Parser and [The Haskell 98 Report](https://www.haskell.org/onlinereport/syntax-iso.html).
