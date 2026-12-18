package dev.todomd.core

/** A named theme family whose variants are ordered darkest → lightest (PLAN.md §7.6). */
data class ThemeFamily(
    val id: String,
    val displayName: String,
    /** Variants in dark→light display order. */
    val themes: List<Theme>,
) {
    init {
        require(id.isNotBlank()) { "Theme family id must not be blank" }
        require(displayName.isNotBlank()) { "Theme family displayName must not be blank" }
        require(themes.isNotEmpty()) { "Theme family $id must have at least one theme" }
    }

    /** Short label for a variant tile inside this family (e.g. "Mocha", "Dark", "Light"). */
    fun shortName(theme: Theme): String {
        val full = theme.displayName
        return when {
            full.equals(displayName, ignoreCase = true) -> if (theme.isLight) "Light" else "Dark"
            full.startsWith(displayName + " ", ignoreCase = true) ->
                full.substring(displayName.length + 1).trim()
            else -> full
        }
    }
}

/**
 * Built-in themes. Catppuccin Mocha with a lavender accent is the default (PLAN.md §7.6).
 * Every theme defines all 12 base roles and all 14 accent roles.
 */
object ThemeCatalog {
    private fun base(
        base: String, mantle: String, crust: String,
        surface0: String, surface1: String, surface2: String,
        overlay0: String, overlay1: String, overlay2: String,
        subtext0: String, subtext1: String, text: String,
    ): Map<BaseRole, String> = Theme.basePalette(
        base, mantle, crust, surface0, surface1, surface2,
        overlay0, overlay1, overlay2, subtext0, subtext1, text,
    )

    private fun accents(
        rosewater: String, flamingo: String, pink: String, mauve: String,
        red: String, maroon: String, peach: String, yellow: String,
        green: String, teal: String, sky: String, sapphire: String,
        blue: String, lavender: String,
    ): Map<AccentRole, String> = Theme.accentPalette(
        rosewater, flamingo, pink, mauve, red, maroon, peach, yellow,
        green, teal, sky, sapphire, blue, lavender,
    )

    // ----- Catppuccin -------------------------------------------------------------------

    val MOCHA: Theme = Theme(
        id = "catppuccin-mocha",
        displayName = "Catppuccin Mocha",
        isLight = false,
        defaultAccent = AccentRole.LAVENDER,
        baseColors = base(
            "#1e1e2e", "#181825", "#11111b",
            "#313244", "#45475a", "#585b70",
            "#6c7086", "#7f849c", "#9399b2",
            "#a6adc8", "#bac2de", "#cdd6f4",
        ),
        accentColors = accents(
            "#f5e0dc", "#f2cdcd", "#f5c2e7", "#cba6f7",
            "#f38ba8", "#eba0ac", "#fab387", "#f9e2af",
            "#a6e3a1", "#94e2d5", "#89dceb", "#74c7ec",
            "#89b4fa", "#b4befe",
        ),
    )

    val MACCHIATO: Theme = Theme(
        id = "catppuccin-macchiato",
        displayName = "Catppuccin Macchiato",
        isLight = false,
        defaultAccent = AccentRole.LAVENDER,
        baseColors = base(
            "#24273a", "#1e2030", "#181926",
            "#363a4f", "#494d64", "#5b6078",
            "#6e738d", "#8087a2", "#939ab7",
            "#a5adcb", "#b8c0e0", "#cad3f5",
        ),
        accentColors = accents(
            "#f4dbd6", "#f0c6c6", "#f5bde6", "#c6a0f6",
            "#ed8796", "#ee99a0", "#f5a97f", "#eed49f",
            "#a6da95", "#8bd5ca", "#91d7e3", "#7dc4e4",
            "#8aadf4", "#b7bdf8",
        ),
    )

    val FRAPPE: Theme = Theme(
        id = "catppuccin-frappe",
        displayName = "Catppuccin Frappé",
        isLight = false,
        defaultAccent = AccentRole.LAVENDER,
        baseColors = base(
            "#303446", "#292c3c", "#232634",
            "#414559", "#51576d", "#626880",
            "#737994", "#838ba7", "#949cbb",
            "#a5adce", "#b5bfe2", "#c6d0f5",
        ),
        accentColors = accents(
            "#f2d5cf", "#eebebe", "#f4b8e4", "#ca9ee6",
            "#e78284", "#ea999c", "#ef9f76", "#e5c890",
            "#a6d189", "#81c8be", "#99d1db", "#85c1dc",
            "#8caaee", "#babbf1",
        ),
    )

    val LATTE: Theme = Theme(
        id = "catppuccin-latte",
        displayName = "Catppuccin Latte",
        isLight = true,
        defaultAccent = AccentRole.LAVENDER,
        baseColors = base(
            "#eff1f5", "#e6e9ef", "#dce0e8",
            "#ccd0da", "#bcc0cc", "#acb0be",
            "#9ca0b0", "#8c8fa1", "#7c7f93",
            "#6c6f85", "#5c5f77", "#4c4f69",
        ),
        accentColors = accents(
            "#dc8a78", "#dd7878", "#ea76cb", "#8839ef",
            "#d20f39", "#e64553", "#fe640b", "#df8e1d",
            "#40a02b", "#179299", "#04a5e5", "#209fb5",
            "#1e66f5", "#7287fd",
        ),
    )

    // ----- Nord -------------------------------------------------------------------------

    val NORD: Theme = Theme(
        id = "nord",
        displayName = "Nord",
        isLight = false,
        defaultAccent = AccentRole.SKY, // frost blue
        baseColors = base(
            "#2e3440", "#292e39", "#242933",
            "#3b4252", "#434c5e", "#4c566a",
            "#616e88", "#7b88a1", "#97a2b8",
            "#d8dee9", "#e5e9f0", "#eceff4",
        ),
        accentColors = accents(
            "#d7c4b8", "#cfa3a3", "#c58caf", "#b48ead",
            "#bf616a", "#a45760", "#d08770", "#ebcb8b",
            "#a3be8c", "#8fbcbb", "#88c0d0", "#81a1c1",
            "#5e81ac", "#b4a7d6",
        ),
    )

    val NORD_LIGHT: Theme = Theme(
        id = "nord-light",
        displayName = "Nord Light",
        isLight = true,
        defaultAccent = AccentRole.SKY,
        baseColors = base(
            "#eceff4", "#e5e9f0", "#d8dee9",
            "#dfe3ec", "#d3d9e5", "#c2c9d6",
            "#97a2b8", "#7b88a1", "#616e88",
            "#4c566a", "#3b4252", "#2e3440",
        ),
        accentColors = accents(
            "#b76e79", "#c26a77", "#b48ead", "#8f6aa8",
            "#bf616a", "#a34d57", "#bf6b3a", "#b58a2a",
            "#5e8a57", "#3f8c8a", "#4f86a8", "#3b7ea1",
            "#5e81ac", "#6d7fa8",
        ),
    )

    // ----- Gruvbox ----------------------------------------------------------------------

    val GRUVBOX_DARK: Theme = Theme(
        id = "gruvbox-dark",
        displayName = "Gruvbox Dark",
        isLight = false,
        defaultAccent = AccentRole.PEACH, // orange
        baseColors = base(
            "#282828", "#1d2021", "#141617",
            "#3c3836", "#504945", "#665c54",
            "#7c6f64", "#928374", "#a89984",
            "#bdae93", "#d5c4a1", "#ebdbb2",
        ),
        accentColors = accents(
            "#e0c7b0", "#df8a8a", "#e48aa5", "#d3869b",
            "#fb4934", "#cc241d", "#fe8019", "#fabd2f",
            "#b8bb26", "#8ec07c", "#83a598", "#6fa8c9",
            "#83a598", "#b8a5d6",
        ),
    )

    val GRUVBOX_LIGHT: Theme = Theme(
        id = "gruvbox-light",
        displayName = "Gruvbox Light",
        isLight = true,
        defaultAccent = AccentRole.TEAL, // aqua
        baseColors = base(
            "#fbf1c7", "#f2e5bc", "#ebdbb2",
            "#e2d3ae", "#d5c4a1", "#bdae93",
            "#a89984", "#928374", "#7c6f64",
            "#665c54", "#504945", "#3c3836",
        ),
        accentColors = accents(
            "#a34d5d", "#9d3f57", "#b16286", "#8f3f71",
            "#9d0006", "#cc241d", "#af3a03", "#b57614",
            "#79740e", "#427b58", "#2a7f8f", "#0e7490",
            "#076678", "#7c5e99",
        ),
    )

    // ----- Material ---------------------------------------------------------------------

    val MATERIAL_DARK: Theme = Theme(
        id = "material-dark",
        displayName = "Material Dark",
        isLight = false,
        defaultAccent = AccentRole.BLUE,
        baseColors = base(
            "#121212", "#0e0e0e", "#000000",
            "#1e1e1e", "#2c2c2c", "#3a3a3a",
            "#616161", "#757575", "#9e9e9e",
            "#bdbdbd", "#e0e0e0", "#ffffff",
        ),
        accentColors = accents(
            "#ef9a9a", "#f48fb1", "#f06292", "#ce93d8",
            "#ef5350", "#e57373", "#ffb74d", "#fff176",
            "#81c784", "#4db6ac", "#4fc3f7", "#64b5f6",
            "#42a5f5", "#b39ddb",
        ),
    )

    val MATERIAL_LIGHT: Theme = Theme(
        id = "material-light",
        displayName = "Material Light",
        isLight = true,
        defaultAccent = AccentRole.BLUE,
        baseColors = base(
            "#fafafa", "#f5f5f5", "#eeeeee",
            "#ffffff", "#f0f0f0", "#e0e0e0",
            "#9e9e9e", "#757575", "#616161",
            "#5f6368", "#424242", "#212121",
        ),
        accentColors = accents(
            "#c62828", "#ad1457", "#d81b60", "#8e24aa",
            "#d32f2f", "#b71c1c", "#ef6c00", "#f9a825",
            "#2e7d32", "#00695c", "#0277bd", "#1565c0",
            "#1976d2", "#5e35b1",
        ),
    )

    // ----- GitHub -----------------------------------------------------------------------

    val GITHUB_DARK: Theme = Theme(
        id = "github-dark",
        displayName = "GitHub Dark",
        isLight = false,
        defaultAccent = AccentRole.BLUE,
        baseColors = base(
            "#0d1117", "#010409", "#000000",
            "#161b22", "#21262d", "#30363d",
            "#484f58", "#6e7681", "#8b949e",
            "#8b949e", "#b1bac4", "#e6edf3",
        ),
        accentColors = accents(
            "#f9a8a8", "#f778ba", "#db61a2", "#bc8cff",
            "#f85149", "#da3633", "#ffa657", "#e3b341",
            "#3fb950", "#39c5cf", "#56d4dd", "#2f81f7",
            "#58a6ff", "#a371f7",
        ),
    )

    val GITHUB_LIGHT: Theme = Theme(
        id = "github-light",
        displayName = "GitHub Light",
        isLight = true,
        defaultAccent = AccentRole.BLUE,
        baseColors = base(
            "#ffffff", "#f6f8fa", "#eaeef2",
            "#f6f8fa", "#eaeef2", "#d0d7de",
            "#8c959f", "#6e7781", "#57606a",
            "#57606a", "#424a53", "#1f2328",
        ),
        accentColors = accents(
            "#c44343", "#bf4b8a", "#bf3989", "#8250df",
            "#cf222e", "#a40e26", "#bc4c00", "#9a6700",
            "#1a7f37", "#1b7c83", "#0e8a9f", "#218bff",
            "#0969da", "#6e40c9",
        ),
    )

    // ----- Dracula ----------------------------------------------------------------------

    val DRACULA: Theme = Theme(
        id = "dracula",
        displayName = "Dracula",
        isLight = false,
        defaultAccent = AccentRole.MAUVE,
        baseColors = base(
            "#282a36", "#21222c", "#191a21",
            "#44475a", "#4f5267", "#5b5e73",
            "#6272a4", "#737da8", "#8a93bd",
            "#b0b6d6", "#d0d4ea", "#f8f8f2",
        ),
        accentColors = accents(
            "#ffd7df", "#ff92b5", "#ff79c6", "#bd93f9",
            "#ff5555", "#ff6e6e", "#ffb86c", "#f1fa8c",
            "#50fa7b", "#6be5d0", "#a4f0ff", "#66d9ef",
            "#8be9fd", "#d0b3ff",
        ),
    )

    // ----- Tokyo Night ------------------------------------------------------------------

    val TOKYO_NIGHT: Theme = Theme(
        id = "tokyo-night",
        displayName = "Tokyo Night",
        isLight = false,
        defaultAccent = AccentRole.BLUE,
        baseColors = base(
            "#1a1b26", "#16161e", "#101014",
            "#292e42", "#333a56", "#414868",
            "#565f89", "#6a74a0", "#8089b3",
            "#9aa5ce", "#a9b1d6", "#c0caf5",
        ),
        accentColors = accents(
            "#f7c6d9", "#f79ab5", "#ff75a0", "#bb9af7",
            "#f7768e", "#db4b4b", "#ff9e64", "#e0af68",
            "#9ece6a", "#73daca", "#7dcfff", "#2ac3de",
            "#7aa2f7", "#9d7cd8",
        ),
    )

    val TOKYO_NIGHT_DAY: Theme = Theme(
        id = "tokyo-night-day",
        displayName = "Tokyo Night Day",
        isLight = true,
        defaultAccent = AccentRole.BLUE,
        baseColors = base(
            "#e1e2e7", "#d5d6db", "#c4c8da",
            "#d5d6db", "#c4c8da", "#b6b9ca",
            "#9699a3", "#73768f", "#5f6385",
            "#6172b0", "#4f5f9f", "#3760bf",
        ),
        accentColors = accents(
            "#d68284", "#c86d7d", "#c75b8c", "#9854f1",
            "#f52a65", "#c53b63", "#b15c00", "#8c6c3e",
            "#587539", "#007197", "#3b8fb0", "#2e7de9",
            "#2b6cd4", "#7847bd",
        ),
    )

    // ----- One Dark ---------------------------------------------------------------------

    val ONE_DARK: Theme = Theme(
        id = "one-dark",
        displayName = "One Dark",
        isLight = false,
        defaultAccent = AccentRole.BLUE,
        baseColors = base(
            "#282c34", "#21252b", "#1b1f23",
            "#353b45", "#3e4451", "#4b5263",
            "#5c6370", "#6b7280", "#7f8794",
            "#9da5b4", "#b6bdc9", "#d7dae0",
        ),
        accentColors = accents(
            "#dcaaa8", "#e68b8b", "#e28fd8", "#c678dd",
            "#e06c75", "#be5046", "#d19a66", "#e5c07b",
            "#98c379", "#56b6c2", "#7ad0db", "#4fa8e0",
            "#61afef", "#a99be8",
        ),
    )

    val ONE_LIGHT: Theme = Theme(
        id = "one-light",
        displayName = "One Light",
        isLight = true,
        defaultAccent = AccentRole.BLUE,
        baseColors = base(
            "#fafafa", "#f0f0f1", "#e5e5e6",
            "#f0f0f1", "#e5e5e6", "#d4d4d6",
            "#a0a1a7", "#80828b", "#696c77",
            "#696c77", "#4b4d57", "#383a42",
        ),
        accentColors = accents(
            "#c95d63", "#d15b6a", "#c678dd", "#a626a4",
            "#e45649", "#a9433b", "#d75f00", "#986801",
            "#50a14f", "#0f8b8d", "#0184bc", "#2b7bb9",
            "#4078f2", "#7c66dc",
        ),
    )

    // ----- Rosé Pine --------------------------------------------------------------------

    val ROSE_PINE: Theme = Theme(
        id = "rose-pine",
        displayName = "Rosé Pine",
        isLight = false,
        defaultAccent = AccentRole.MAUVE, // iris
        baseColors = base(
            "#191724", "#1f1d2e", "#16141f",
            "#26233a", "#2e2b44", "#403d52",
            "#6e6a86", "#7e7a96", "#908caa",
            "#a5a0bc", "#b8b4cc", "#e0def4",
        ),
        accentColors = accents(
            "#ebbcba", "#e8a0b0", "#eb6f92", "#c4a7e7",
            "#eb6f92", "#b4637a", "#f5a97f", "#f6c177",
            "#9fc7a5", "#7fc8c0", "#9ccfd8", "#5a94ad",
            "#31748f", "#d5c0f0",
        ),
    )

    val ROSE_PINE_DAWN: Theme = Theme(
        id = "rose-pine-dawn",
        displayName = "Rosé Pine Dawn",
        isLight = true,
        defaultAccent = AccentRole.MAUVE,
        baseColors = base(
            "#faf4ed", "#f2e9e1", "#dfdad9",
            "#fffaf3", "#f4ede8", "#dfdad9",
            "#9893a5", "#797593", "#6f6b86",
            "#797593", "#6e6a86", "#575279",
        ),
        accentColors = accents(
            "#d7827e", "#cf7a80", "#b4637a", "#907aa9",
            "#b4637a", "#8f475f", "#ea9d34", "#c98f2e",
            "#4f8f73", "#56949f", "#5b9bb0", "#3f7fa3",
            "#286983", "#8a79a8",
        ),
    )

    // ----- Ayu --------------------------------------------------------------------------

    val AYU_DARK: Theme = Theme(
        id = "ayu-dark",
        displayName = "Ayu Dark",
        isLight = false,
        defaultAccent = AccentRole.BLUE,
        baseColors = base(
            "#0b0e14", "#070a0f", "#05070b",
            "#131721", "#1c212c", "#2a303c",
            "#565b66", "#6c7380", "#8a919c",
            "#7f858f", "#a0a3a8", "#bfbdb6",
        ),
        accentColors = accents(
            "#ffb8c6", "#ff9daa", "#f08fb0", "#d2a6ff",
            "#f07178", "#d95765", "#ff8f40", "#ffb454",
            "#aad94c", "#73d0c8", "#5ccfe6", "#59c2ff",
            "#39bae6", "#c2a6ff",
        ),
    )

    // ----- Solarized --------------------------------------------------------------------

    private val SOLARIZED_ACCENTS: Map<AccentRole, String> = accents(
        "#d8a0a0", "#d9758f", "#d33682", "#6c71c4",
        "#dc322f", "#b52b25", "#cb4b16", "#b58900",
        "#859900", "#2aa198", "#4fb8c9", "#3a9fd6",
        "#268bd2", "#8f9fe0",
    )

    val SOLARIZED_DARK: Theme = Theme(
        id = "solarized-dark",
        displayName = "Solarized Dark",
        isLight = false,
        defaultAccent = AccentRole.BLUE,
        baseColors = base(
            "#002b36", "#00232b", "#001d24",
            "#073642", "#0e4654", "#1a5666",
            "#586e75", "#657b83", "#839496",
            "#93a1a1", "#b5c2c2", "#eee8d5",
        ),
        accentColors = SOLARIZED_ACCENTS,
    )

    val SOLARIZED_LIGHT: Theme = Theme(
        id = "solarized-light",
        displayName = "Solarized Light",
        isLight = true,
        defaultAccent = AccentRole.BLUE,
        baseColors = base(
            "#fdf6e3", "#f7f0dd", "#eee8d5",
            "#e6e0cc", "#dcd5c0", "#cfc8b2",
            "#93a1a1", "#839496", "#657b83",
            "#586e75", "#3f565e", "#073642",
        ),
        accentColors = SOLARIZED_ACCENTS,
    )

    /** All built-in themes in display order. */
    val all: List<Theme> = listOf(
        MOCHA,
        MACCHIATO,
        FRAPPE,
        LATTE,
        NORD,
        NORD_LIGHT,
        GRUVBOX_DARK,
        GRUVBOX_LIGHT,
        MATERIAL_DARK,
        MATERIAL_LIGHT,
        GITHUB_DARK,
        GITHUB_LIGHT,
        TOKYO_NIGHT,
        TOKYO_NIGHT_DAY,
        ONE_DARK,
        ONE_LIGHT,
        ROSE_PINE,
        ROSE_PINE_DAWN,
        AYU_DARK,
        DRACULA,
        SOLARIZED_DARK,
        SOLARIZED_LIGHT,
    )

    /** Theme families in Settings display order; each family's variants are dark→light. */
    val families: List<ThemeFamily> = listOf(
        ThemeFamily("catppuccin", "Catppuccin", listOf(MOCHA, MACCHIATO, FRAPPE, LATTE)),
        ThemeFamily("nord", "Nord", listOf(NORD, NORD_LIGHT)),
        ThemeFamily("gruvbox", "Gruvbox", listOf(GRUVBOX_DARK, GRUVBOX_LIGHT)),
        ThemeFamily("material", "Material", listOf(MATERIAL_DARK, MATERIAL_LIGHT)),
        ThemeFamily("github", "GitHub", listOf(GITHUB_DARK, GITHUB_LIGHT)),
        ThemeFamily("tokyo-night", "Tokyo Night", listOf(TOKYO_NIGHT, TOKYO_NIGHT_DAY)),
        ThemeFamily("one", "One", listOf(ONE_DARK, ONE_LIGHT)),
        ThemeFamily("rose-pine", "Rosé Pine", listOf(ROSE_PINE, ROSE_PINE_DAWN)),
        ThemeFamily("ayu", "Ayu", listOf(AYU_DARK)),
        ThemeFamily("dracula", "Dracula", listOf(DRACULA)),
        ThemeFamily("solarized", "Solarized", listOf(SOLARIZED_DARK, SOLARIZED_LIGHT)),
    )

    /** Default look: Catppuccin Mocha with a lavender accent. */
    val default: Theme = MOCHA

    val defaultAccentRole: AccentRole = MOCHA.defaultAccent

    private val byId: Map<String, Theme> = all.associateBy { it.id }

    fun byId(id: String): Theme? = byId[id]

    /** Resolve a stored theme id, falling back to the default theme. */
    fun byIdOrDefault(id: String?): Theme = id?.let { byId[it] } ?: default
}
