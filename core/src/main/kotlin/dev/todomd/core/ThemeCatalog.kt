package dev.todomd.core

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
        GRUVBOX_DARK,
        GRUVBOX_LIGHT,
        DRACULA,
        TOKYO_NIGHT,
        ONE_DARK,
        ROSE_PINE,
        SOLARIZED_DARK,
        SOLARIZED_LIGHT,
    )

    /** Default look: Catppuccin Mocha with a lavender accent. */
    val default: Theme = MOCHA

    val defaultAccentRole: AccentRole = MOCHA.defaultAccent

    private val byId: Map<String, Theme> = all.associateBy { it.id }

    fun byId(id: String): Theme? = byId[id]

    /** Resolve a stored theme id, falling back to the default theme. */
    fun byIdOrDefault(id: String?): Theme = id?.let { byId[it] } ?: default
}
