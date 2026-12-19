package boo.fox.haskelllsp.hpack.schema

import boo.fox.haskelllsp.hpack.psi.HpackEntry
import boo.fox.haskelllsp.hpack.psi.HpackMapping
import boo.fox.haskelllsp.hpack.psi.HpackSequence
import boo.fox.haskelllsp.hpack.psi.HpackSequenceItem

enum class HpackContext {
    ROOT,
    COMMON,
    LIBRARY,
    EXECUTABLE,
    TEST,
    BENCHMARK,
    INTERNAL_LIBRARY,
    FLAG,
    WHEN,
    CUSTOM_SETUP,
    EXECUTABLES_MAP,
    TESTS_MAP,
    BENCHMARKS_MAP,
    INTERNAL_LIBRARIES_MAP,
    FLAGS_MAP,
    UNKNOWN,
}

enum class HpackValueKind { SCALAR, SEQUENCE, MAPPING }

enum class HpackValueRole {
    NONE,
    BOOL,
    DEPENDENCY,
    EXTENSION,
    CONDITION,
    DIR,
    FILE,
    FILE_GLOB,
    MODULE,
    MAIN_FILE,
}

enum class HpackChildKind {
    NONE,
    FIXED_CONTEXT,
    COMPONENT_MAP,
    FLAGS_MAP,
    WHEN,
    DEFAULTS,
}

data class HpackKeySpec(
    val name: String,
    val kinds: Set<HpackValueKind>,
    val role: HpackValueRole = HpackValueRole.NONE,
    val childKind: HpackChildKind = HpackChildKind.NONE,
    val childContext: HpackContext? = null,
    val description: String = "",
    val required: Boolean = false,
) {
    val kindSummary: String
        get() = when (kinds) {
            setOf(HpackValueKind.SCALAR) -> "scalar"
            setOf(HpackValueKind.SEQUENCE) -> "sequence"
            setOf(HpackValueKind.MAPPING) -> "mapping"
            setOf(HpackValueKind.SCALAR, HpackValueKind.SEQUENCE) -> "scalar or sequence"
            setOf(HpackValueKind.MAPPING, HpackValueKind.SEQUENCE) -> "mapping or sequence"
            else -> kinds.joinToString(" or ") { it.name.lowercase() }
        }
}

object HpackSchema {
    private val SCALAR = setOf(HpackValueKind.SCALAR)
    private val SEQUENCE = setOf(HpackValueKind.SEQUENCE)
    private val MAPPING = setOf(HpackValueKind.MAPPING)
    private val SCALAR_OR_SEQ = setOf(HpackValueKind.SCALAR, HpackValueKind.SEQUENCE)
    private val MAPPING_OR_SEQ = setOf(HpackValueKind.MAPPING, HpackValueKind.SEQUENCE)

    private fun scalar(name: String, desc: String, role: HpackValueRole = HpackValueRole.NONE, required: Boolean = false) =
        HpackKeySpec(name, SCALAR, role = role, description = desc, required = required)

    private fun sequence(name: String, desc: String, role: HpackValueRole = HpackValueRole.NONE) =
        HpackKeySpec(name, SEQUENCE, role = role, description = desc)

    private fun list(name: String, desc: String, role: HpackValueRole = HpackValueRole.NONE) =
        HpackKeySpec(name, SCALAR_OR_SEQ, role = role, description = desc)

    private val COMMON_SPECS: List<HpackKeySpec> = listOf(
        HpackKeySpec("when", MAPPING_OR_SEQ, childKind = HpackChildKind.WHEN, description = "Conditional settings for the enclosing section."),
        list("source-dirs", "Directories containing Haskell source files.", HpackValueRole.DIR),
        list("dependencies", "Package dependencies with optional version bounds.", HpackValueRole.DEPENDENCY),
        list("default-extensions", "GHC extensions enabled for all modules.", HpackValueRole.EXTENSION),
        list("other-extensions", "GHC extensions used by some modules.", HpackValueRole.EXTENSION),
        list("extensions", "GHC extensions enabled for all modules (alias of default-extensions).", HpackValueRole.EXTENSION),
        list("ghc-options", "Options passed to GHC."),
        list("ghc-prof-options", "Options passed to GHC for profiling builds."),
        list("ghc-shared-options", "Options passed to GHC for shared builds."),
        list("ghcjs-options", "Options passed to GHCJS."),
        list("cpp-options", "Options passed to the C preprocessor."),
        list("cc-options", "Options passed to the C compiler."),
        list("ld-options", "Options passed to the linker."),
        list("c-sources", "C source files or glob patterns.", HpackValueRole.FILE_GLOB),
        list("cxx-sources", "C++ source files or glob patterns.", HpackValueRole.FILE_GLOB),
        list("js-sources", "JavaScript source files or glob patterns.", HpackValueRole.FILE_GLOB),
        list("asm-sources", "Assembly source files or glob patterns.", HpackValueRole.FILE_GLOB),
        list("extra-libraries", "System libraries to link."),
        list("extra-lib-dirs", "Directories searched for libraries.", HpackValueRole.DIR),
        list("extra-lib-dirs-static", "Directories searched for static libraries.", HpackValueRole.DIR),
        list("extra-lib-dirs-dynamic", "Directories searched for dynamic libraries.", HpackValueRole.DIR),
        list("include-dirs", "Directories searched for header files.", HpackValueRole.DIR),
        list("install-includes", "Header files to install.", HpackValueRole.FILE),
        list("pkg-config-dependencies", "Packages resolved through pkg-config.", HpackValueRole.DEPENDENCY),
        list("build-tools", "Build tools required to build the component.", HpackValueRole.DEPENDENCY),
        list("system-build-tools", "System build tools required to build the component.", HpackValueRole.DEPENDENCY),
        list("frameworks", "macOS frameworks to link."),
        list("extra-framework-dirs", "Directories searched for macOS frameworks.", HpackValueRole.DIR),
        scalar("buildable", "Whether this component is built (default: true).", HpackValueRole.BOOL),
    )

    private val COMPONENT_EXTRA_SPECS: List<HpackKeySpec> = listOf(
        list("other-modules", "Haskell modules used by the component but not exposed.", HpackValueRole.MODULE),
    )

    private val LIBRARY_SPECS: List<HpackKeySpec> = COMMON_SPECS + COMPONENT_EXTRA_SPECS + listOf(
        list("exposed-modules", "Modules exposed by the library.", HpackValueRole.MODULE),
        list("reexported-modules", "Modules re-exported by the library.", HpackValueRole.MODULE),
        list("signatures", "Backpack signature modules.", HpackValueRole.MODULE),
    )

    private val EXECUTABLE_SPECS: List<HpackKeySpec> = COMMON_SPECS + COMPONENT_EXTRA_SPECS + listOf(
        scalar("main", "Main module source file, relative to source-dirs or the package root.", HpackValueRole.MAIN_FILE),
    )

    private val TEST_SPECS = EXECUTABLE_SPECS
    private val BENCHMARK_SPECS = EXECUTABLE_SPECS
    private val INTERNAL_LIBRARY_SPECS = LIBRARY_SPECS

    private val FLAG_SPECS: List<HpackKeySpec> = listOf(
        scalar("description", "Human-readable description of the flag."),
        scalar("manual", "Whether the flag is manually specified by the user.", HpackValueRole.BOOL),
        scalar("default", "Default value of the flag.", HpackValueRole.BOOL),
    )

    private val WHEN_SPECS: List<HpackKeySpec> = listOf(
        scalar("condition", "Condition under which the then-branch applies.", HpackValueRole.CONDITION),
        HpackKeySpec("then", MAPPING, description = "Settings applied when the condition is true."),
        HpackKeySpec("else", MAPPING, description = "Settings applied when the condition is false."),
    )

    private val CUSTOM_SETUP_SPECS: List<HpackKeySpec> = listOf(
        list("dependencies", "Dependencies of the custom Setup.hs script.", HpackValueRole.DEPENDENCY),
    )

    private val ROOT_SPECS: List<HpackKeySpec> = COMMON_SPECS + listOf(
        scalar("name", "Package name.", required = true),
        scalar("version", "Package version."),
        scalar("synopsis", "Short package synopsis."),
        scalar("description", "Long package description."),
        scalar("home", "Project home page URL."),
        scalar("bug-reports", "Issue tracker URL."),
        scalar("maintainer", "Package maintainer."),
        scalar("author", "Package author."),
        scalar("copyright", "Copyright notice."),
        scalar("category", "Package category."),
        scalar("license", "Package license identifier."),
        scalar("license-file", "License file path.", HpackValueRole.FILE),
        list("license-files", "License file paths or glob patterns.", HpackValueRole.FILE_GLOB),
        scalar("tested-with", "GHC versions the package is tested with."),
        scalar("stability", "Package stability."),
        scalar("build-type", "Cabal build type (Simple, Custom, ...)."),
        scalar("github", "GitHub repository identifier (owner/repo)."),
        scalar("git", "Git repository URL."),
        scalar("spec-version", "hpack specification version."),
        scalar("language", "Default Haskell language edition."),
        scalar("default-language", "Default Haskell language edition."),
        scalar("data-dir", "Directory containing package data files.", HpackValueRole.DIR),
        list("data-files", "Data files installed with the package.", HpackValueRole.FILE_GLOB),
        list("extra-source-files", "Additional source files included in the package.", HpackValueRole.FILE_GLOB),
        list("extra-doc-files", "Additional documentation files included in the package.", HpackValueRole.FILE_GLOB),
        list("extra-files", "Additional files included in the package.", HpackValueRole.FILE_GLOB),
        HpackKeySpec("flags", MAPPING, childKind = HpackChildKind.FLAGS_MAP, description = "Conditional build flags."),
        HpackKeySpec("library", MAPPING, childKind = HpackChildKind.FIXED_CONTEXT, childContext = HpackContext.LIBRARY, description = "Main library section."),
        HpackKeySpec("executables", MAPPING, childKind = HpackChildKind.COMPONENT_MAP, childContext = HpackContext.EXECUTABLE, description = "Executable components."),
        HpackKeySpec("tests", MAPPING, childKind = HpackChildKind.COMPONENT_MAP, childContext = HpackContext.TEST, description = "Test suite components."),
        HpackKeySpec("benchmarks", MAPPING, childKind = HpackChildKind.COMPONENT_MAP, childContext = HpackContext.BENCHMARK, description = "Benchmark components."),
        HpackKeySpec("internal-libraries", MAPPING, childKind = HpackChildKind.COMPONENT_MAP, childContext = HpackContext.INTERNAL_LIBRARY, description = "Internal library components."),
        HpackKeySpec("custom-setup", MAPPING, childKind = HpackChildKind.FIXED_CONTEXT, childContext = HpackContext.CUSTOM_SETUP, description = "Custom Setup.hs dependencies."),
        HpackKeySpec("defaults", MAPPING, childKind = HpackChildKind.DEFAULTS, description = "Default settings inherited by all components."),
        HpackKeySpec("verbatim", MAPPING_OR_SEQ, description = "Verbatim Cabal fields added to the generated file."),
    )

    fun specsFor(context: HpackContext): List<HpackKeySpec> = when (context) {
        HpackContext.ROOT -> ROOT_SPECS
        HpackContext.COMMON -> COMMON_SPECS
        HpackContext.LIBRARY -> LIBRARY_SPECS
        HpackContext.EXECUTABLE -> EXECUTABLE_SPECS
        HpackContext.TEST -> TEST_SPECS
        HpackContext.BENCHMARK -> BENCHMARK_SPECS
        HpackContext.INTERNAL_LIBRARY -> INTERNAL_LIBRARY_SPECS
        HpackContext.FLAG -> FLAG_SPECS
        HpackContext.WHEN -> WHEN_SPECS
        HpackContext.CUSTOM_SETUP -> CUSTOM_SETUP_SPECS
        HpackContext.EXECUTABLES_MAP, HpackContext.TESTS_MAP, HpackContext.BENCHMARKS_MAP,
        HpackContext.INTERNAL_LIBRARIES_MAP, HpackContext.FLAGS_MAP -> emptyList()
        HpackContext.UNKNOWN -> emptyList()
    }

    fun findSpec(context: HpackContext, key: String): HpackKeySpec? =
        specsFor(context).firstOrNull { it.name == key }

    fun isKnownRootKey(key: String): Boolean = ROOT_SPECS.any { it.name == key }

    fun isKnownExtension(extension: String): Boolean {
        val normalized = extension.removePrefix("No")
        return normalized in KNOWN_EXTENSIONS
    }

    fun extensionSuggestions(): List<String> = KNOWN_EXTENSIONS.sorted()

    fun contextForMapping(mapping: HpackMapping): HpackContext {
        val parent = mapping.parent
        if (parent is HpackSequenceItem) {
            val sequence = parent.parent as? HpackSequence
            val whenEntry = sequence?.parent as? HpackEntry
            if (whenEntry?.keyName == "when") {
                return HpackContext.WHEN
            }
            return HpackContext.UNKNOWN
        }
        val parentEntry = parent as? HpackEntry ?: return HpackContext.ROOT
        val parentKey = parentEntry.keyName ?: return HpackContext.UNKNOWN

        // Handle then/else inside when blocks: inherit the context of the enclosing section.
        if (parentKey == "then" || parentKey == "else") {
            val whenEntry = findEnclosingWhenEntry(parentEntry)
            val enclosingMapping = whenEntry?.parent as? HpackMapping
            return if (enclosingMapping != null) contextForMapping(enclosingMapping) else HpackContext.ROOT
        }

        when (parentKey) {
            "library" -> return HpackContext.LIBRARY
            "custom-setup" -> return HpackContext.CUSTOM_SETUP
            "defaults" -> return HpackContext.COMMON
            "when" -> return HpackContext.WHEN
            "executables" -> return HpackContext.EXECUTABLES_MAP
            "tests" -> return HpackContext.TESTS_MAP
            "benchmarks" -> return HpackContext.BENCHMARKS_MAP
            "internal-libraries" -> return HpackContext.INTERNAL_LIBRARIES_MAP
            "flags" -> return HpackContext.FLAGS_MAP
        }

        val containerMapping = parentEntry.parent as? HpackMapping
        if (containerMapping != null) {
            val containerKey = (containerMapping.parent as? HpackEntry)?.keyName
            when (containerKey) {
                "executables" -> return HpackContext.EXECUTABLE
                "tests" -> return HpackContext.TEST
                "benchmarks" -> return HpackContext.BENCHMARK
                "internal-libraries" -> return HpackContext.INTERNAL_LIBRARY
                "flags" -> return HpackContext.FLAG
            }
        }

        // A single `when` mapping whose parent entry is `when` was handled above.
        val grandParent = mapping.parent?.parent?.parent
        if (grandParent is HpackEntry && grandParent.keyName == "when") {
            val enclosing = grandParent.parent as? HpackMapping
            if (enclosing != null) return contextForMapping(enclosing)
        }

        return HpackContext.UNKNOWN
    }

    fun contextForMappingAt(mapping: HpackMapping): HpackContext {
        val direct = contextForMapping(mapping)
        if (direct != HpackContext.UNKNOWN) return direct
        // Mapping inside a sequence item of a when block.
        val sequenceItem = mapping.parent as? HpackSequenceItem ?: return direct
        val sequence = sequenceItem.parent as? HpackSequence ?: return direct
        val whenEntry = sequence.parent as? HpackEntry ?: return direct
        if (whenEntry.keyName != "when") return direct
        val enclosing = whenEntry.parent as? HpackMapping ?: return direct
        return contextForMapping(enclosing)
    }

    private fun findEnclosingWhenEntry(entry: HpackEntry): HpackEntry? {
        var current = entry.parent
        while (current != null) {
            if (current is HpackSequenceItem) {
                val sequence = current.parent as? HpackSequence
                val whenEntry = sequence?.parent as? HpackEntry
                if (whenEntry?.keyName == "when") return whenEntry
            }
            if (current is HpackEntry && current.keyName == "when") return current
            current = current.parent
        }
        return null
    }

    fun contextForKeyCompletion(mapping: HpackMapping): HpackContext = contextForMappingAt(mapping)

    val KNOWN_EXTENSIONS: Set<String> = setOf(
        "AllowAmbiguousTypes", "AlternativeLayoutRule", "AlternativeLayoutRuleTransitional",
        "ApplicativeDo", "Arrows", "AutoDeriveTypeable", "BangPatterns", "BinaryLiterals",
        "BlockArguments", "CApiFFI", "CPP", "ConstrainedClassMethods", "ConstraintKinds",
        "CUSKs", "DataKinds", "DatatypeContexts", "DeepSubsumption", "DefaultSignatures",
        "DeriveAnyClass", "DeriveDataTypeable", "DeriveFoldable", "DeriveFunctor",
        "DeriveGeneric", "DeriveLift", "DeriveTraversable", "DerivingStrategies",
        "DerivingVia", "DisambiguateRecordFields", "DoAndIfThenElse", "DoRec",
        "DuplicateRecordFields", "EmptyCase", "EmptyDataDecls", "EmptyDataDeriving",
        "ExistentialQuantification", "ExplicitForAll", "ExplicitNamespaces", "ExtendedDefaultRules",
        "ExtendedLiterals", "FieldSelectors", "FlexibleContexts", "FlexibleInstances",
        "ForeignFunctionInterface", "FunctionalDependencies", "GADTSyntax", "GADTs",
        "GeneralisedNewtypeDeriving", "GeneralizedNewtypeDeriving", "GeneralisedNewtypeDeriving",
        "GHC2021", "GHC2024", "GHCForeignImportPrim", "Haskell2010", "Haskell98",
        "HexFloatLiterals", "ImplicitParams", "ImplicitPrelude", "ImportQualifiedPost",
        "ImpredicativeTypes", "IncoherentInstances", "InstanceSigs", "InterruptibleFFI",
        "JavaScriptFFI", "KindSignatures", "LambdaCase", "LexicalNegation", "LiberalTypeSynonyms",
        "LinearTypes", "ListTuplePuns", "MagicHash", "MonadComprehensions", "MonadFailDesugaring",
        "MonoLocalBinds", "MonomorphismRestriction", "MultiParamTypeClasses", "MultiWayIf",
        "MultilineStrings", "NamedDefaults", "NamedFieldPuns", "NamedWildCards", "NegativeLiterals",
        "NondecreasingIndentation", "NullaryTypeClasses", "NumDecimals", "NumericUnderscores",
        "OverlappingInstances", "OverloadedLabels", "OverloadedLists", "OverloadedRecordDot",
        "OverloadedRecordUpdate", "OverloadedStrings", "PackageImports", "ParallelArrays",
        "ParallelListComp", "PartialTypeSignatures", "PatternGuards", "PatternSignatures",
        "PatternSynonyms", "PolyKinds", "PolymorphicComponents", "PostfixOperators",
        "QualifiedDo", "QuantifiedConstraints", "QuasiQuotes", "Rank2Types", "RankNTypes",
        "RebindableSyntax", "RecordPuns", "RecordWildCards", "RecursiveDo", "RelaxedLayout",
        "RelaxedPolyRec", "RoleAnnotations", "Safe", "ScopedTypeVariables", "StandaloneDeriving",
        "StandaloneKindSignatures", "StarIsType", "StaticPointers", "Strict", "StrictData",
        "TemplateHaskell", "TemplateHaskellQuotes", "TraditionalRecordSyntax", "TransformListComp",
        "TupleSections", "TypeAbstractions", "TypeApplications", "TypeData", "TypeFamilies",
        "TypeFamilyDependencies", "TypeInType", "TypeOperators", "TypeSynonymInstances",
        "UnboxedSums", "UnboxedTuples", "UndecidableInstances", "UndecidableSuperClasses",
        "UnicodeSyntax", "UnliftedDatatypes", "UnliftedFFITypes", "UnliftedNewtypes",
        "Unsafe", "ViewPatterns",
    )
}
