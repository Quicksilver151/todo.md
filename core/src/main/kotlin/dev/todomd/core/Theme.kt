package dev.todomd.core

/** Background / surface / text roles every theme must define. */
enum class BaseRole {
    BASE,
    MANTLE,
    CRUST,
    SURFACE0,
    SURFACE1,
    SURFACE2,
    OVERLAY0,
    OVERLAY1,
    OVERLAY2,
    SUBTEXT0,
    SUBTEXT1,
    TEXT,
}

/** The 14 accent roles every theme must define; one is chosen as the app's main accent. */
enum class AccentRole(val displayName: String) {
    ROSEWATER("Rosewater"),
    FLAMINGO("Flamingo"),
    PINK("Pink"),
    MAUVE("Mauve"),
    RED("Red"),
    MAROON("Maroon"),
    PEACH("Peach"),
    YELLOW("Yellow"),
    GREEN("Green"),
    TEAL("Teal"),
    SKY("Sky"),
    SAPPHIRE("Sapphire"),
    BLUE("Blue"),
    LAVENDER("Lavender"),
}

/**
 * A complete color theme. All values are lowercase `#rrggbb` strings; every base role and
 * every accent role is always present, so accent choices carry over between themes by role.
 */
class Theme(
    val id: String,
    val displayName: String,
    val isLight: Boolean,
    val defaultAccent: AccentRole,
    private val baseColors: Map<BaseRole, String>,
    private val accentColors: Map<AccentRole, String>,
) {
    init {
        require(id.isNotBlank()) { "Theme id must not be blank" }
        require(displayName.isNotBlank()) { "Theme displayName must not be blank" }
        require(baseColors.keys == BaseRole.entries.toSet()) {
            "Theme $id is missing base roles: ${BaseRole.entries.toSet() - baseColors.keys}"
        }
        require(accentColors.keys == AccentRole.entries.toSet()) {
            "Theme $id is missing accent roles: ${AccentRole.entries.toSet() - accentColors.keys}"
        }
        for ((role, hex) in baseColors) {
            require(HEX_COLOR.matches(hex)) { "Theme $id base role $role has invalid color '$hex'" }
        }
        for ((role, hex) in accentColors) {
            require(HEX_COLOR.matches(hex)) { "Theme $id accent role $role has invalid color '$hex'" }
        }
    }

    fun baseHex(role: BaseRole): String = baseColors.getValue(role)

    fun accentHex(role: AccentRole): String = accentColors.getValue(role)

    val allBaseColors: Map<BaseRole, String> get() = baseColors
    val allAccentColors: Map<AccentRole, String> get() = accentColors

    override fun toString(): String = "Theme($id)"

    companion object {
        private val HEX_COLOR = Regex("^#[0-9a-f]{6}$")

        internal fun basePalette(
            base: String,
            mantle: String,
            crust: String,
            surface0: String,
            surface1: String,
            surface2: String,
            overlay0: String,
            overlay1: String,
            overlay2: String,
            subtext0: String,
            subtext1: String,
            text: String,
        ): Map<BaseRole, String> = linkedMapOf(
            BaseRole.BASE to base,
            BaseRole.MANTLE to mantle,
            BaseRole.CRUST to crust,
            BaseRole.SURFACE0 to surface0,
            BaseRole.SURFACE1 to surface1,
            BaseRole.SURFACE2 to surface2,
            BaseRole.OVERLAY0 to overlay0,
            BaseRole.OVERLAY1 to overlay1,
            BaseRole.OVERLAY2 to overlay2,
            BaseRole.SUBTEXT0 to subtext0,
            BaseRole.SUBTEXT1 to subtext1,
            BaseRole.TEXT to text,
        )

        internal fun accentPalette(
            rosewater: String,
            flamingo: String,
            pink: String,
            mauve: String,
            red: String,
            maroon: String,
            peach: String,
            yellow: String,
            green: String,
            teal: String,
            sky: String,
            sapphire: String,
            blue: String,
            lavender: String,
        ): Map<AccentRole, String> = linkedMapOf(
            AccentRole.ROSEWATER to rosewater,
            AccentRole.FLAMINGO to flamingo,
            AccentRole.PINK to pink,
            AccentRole.MAUVE to mauve,
            AccentRole.RED to red,
            AccentRole.MAROON to maroon,
            AccentRole.PEACH to peach,
            AccentRole.YELLOW to yellow,
            AccentRole.GREEN to green,
            AccentRole.TEAL to teal,
            AccentRole.SKY to sky,
            AccentRole.SAPPHIRE to sapphire,
            AccentRole.BLUE to blue,
            AccentRole.LAVENDER to lavender,
        )
    }
}
