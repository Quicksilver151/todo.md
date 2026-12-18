package com.renderinguser.todomd

/** One selectable launcher icon variant: manifest alias + adaptive icon resources. */
data class AppIconVariant(
    val id: String,
    val displayName: String,
    /** Adaptive/legacy launcher icon resource referenced by the manifest aliases. */
    val iconRes: Int,
    /** Foreground vector drawable used by Settings previews to draw the tile ourselves. */
    val foregroundRes: Int,
    /** Solid tile background color resource (Mocha mantle / Latte mantle_light). */
    val backgroundRes: Int,
    /** Fully qualified class name of the `<activity-alias>` entry for this variant. */
    val aliasClassName: String,
    val isDefault: Boolean = false,
    /** True for the light Catppuccin Latte tile variants. */
    val isLight: Boolean = false,
)

/**
 * Pure decision for reconciling PackageManager alias state with the stored icon choice.
 * [aliasesToDisable] always lists every non-chosen catalog alias; [needsChange] is false only
 * when the chosen alias is enabled and no other catalog alias is.
 */
data class AliasSwitchPlan(
    val targetVariantId: String,
    val aliasToEnable: String,
    val aliasesToDisable: List<String>,
    val needsChange: Boolean,
)

/**
 * The built-in launcher icon variants (PLAN.md §7.7). Ids are stable and persisted in
 * SharedPreferences; `default` is the old app's todo.md M-check mark.
 */
object IconCatalog {
    const val DEFAULT_ID = "default"

    val variants: List<AppIconVariant> = listOf(
        AppIconVariant(
            id = DEFAULT_ID,
            displayName = "todo.md",
            iconRes = R.mipmap.ic_launcher_default,
            foregroundRes = R.drawable.ic_launcher_fg_default,
            backgroundRes = R.color.mantle,
            aliasClassName = "com.renderinguser.todomd.IconDefault",
            isDefault = true,
        ),
        AppIconVariant(
            id = "default-light",
            displayName = "todo.md Light",
            iconRes = R.mipmap.ic_launcher_default_light,
            foregroundRes = R.drawable.ic_launcher_fg_default_light,
            backgroundRes = R.color.mantle_light,
            aliasClassName = "com.renderinguser.todomd.IconDefaultLight",
            isLight = true,
        ),
        AppIconVariant(
            id = "check",
            displayName = "Check",
            iconRes = R.mipmap.ic_launcher_check,
            foregroundRes = R.drawable.ic_launcher_fg_check,
            backgroundRes = R.color.mantle,
            aliasClassName = "com.renderinguser.todomd.IconCheck",
        ),
        AppIconVariant(
            id = "check-light",
            displayName = "Check Light",
            iconRes = R.mipmap.ic_launcher_check_light,
            foregroundRes = R.drawable.ic_launcher_fg_check_light,
            backgroundRes = R.color.mantle_light,
            aliasClassName = "com.renderinguser.todomd.IconCheckLight",
            isLight = true,
        ),
        AppIconVariant(
            id = "star",
            displayName = "Star",
            iconRes = R.mipmap.ic_launcher_star,
            foregroundRes = R.drawable.ic_launcher_fg_star,
            backgroundRes = R.color.mantle,
            aliasClassName = "com.renderinguser.todomd.IconStar",
        ),
        AppIconVariant(
            id = "star-light",
            displayName = "Star Light",
            iconRes = R.mipmap.ic_launcher_star_light,
            foregroundRes = R.drawable.ic_launcher_fg_star_light,
            backgroundRes = R.color.mantle_light,
            aliasClassName = "com.renderinguser.todomd.IconStarLight",
            isLight = true,
        ),
        AppIconVariant(
            id = "question",
            displayName = "Question",
            iconRes = R.mipmap.ic_launcher_question,
            foregroundRes = R.drawable.ic_launcher_fg_question,
            backgroundRes = R.color.mantle,
            aliasClassName = "com.renderinguser.todomd.IconQuestion",
        ),
        AppIconVariant(
            id = "question-light",
            displayName = "Question Light",
            iconRes = R.mipmap.ic_launcher_question_light,
            foregroundRes = R.drawable.ic_launcher_fg_question_light,
            backgroundRes = R.color.mantle_light,
            aliasClassName = "com.renderinguser.todomd.IconQuestionLight",
            isLight = true,
        ),
        AppIconVariant(
            id = "in-progress",
            displayName = "In progress",
            iconRes = R.mipmap.ic_launcher_in_progress,
            foregroundRes = R.drawable.ic_launcher_fg_in_progress,
            backgroundRes = R.color.mantle,
            aliasClassName = "com.renderinguser.todomd.IconInProgress",
        ),
        AppIconVariant(
            id = "in-progress-light",
            displayName = "In progress Light",
            iconRes = R.mipmap.ic_launcher_in_progress_light,
            foregroundRes = R.drawable.ic_launcher_fg_in_progress_light,
            backgroundRes = R.color.mantle_light,
            aliasClassName = "com.renderinguser.todomd.IconInProgressLight",
            isLight = true,
        ),
        AppIconVariant(
            id = "important",
            displayName = "Important",
            iconRes = R.mipmap.ic_launcher_important,
            foregroundRes = R.drawable.ic_launcher_fg_important,
            backgroundRes = R.color.mantle,
            aliasClassName = "com.renderinguser.todomd.IconImportant",
        ),
        AppIconVariant(
            id = "important-light",
            displayName = "Important Light",
            iconRes = R.mipmap.ic_launcher_important_light,
            foregroundRes = R.drawable.ic_launcher_fg_important_light,
            backgroundRes = R.color.mantle_light,
            aliasClassName = "com.renderinguser.todomd.IconImportantLight",
            isLight = true,
        ),
    )

    val default: AppIconVariant = variants.first { it.id == DEFAULT_ID && it.isDefault }

    init {
        require(variants.count { it.isDefault } == 1) { "Exactly one default icon variant is required" }
        require(variants.map { it.id }.toSet().size == variants.size) { "Icon variant ids must be unique" }
        require(variants.map { it.aliasClassName }.toSet().size == variants.size) {
            "Icon alias class names must be unique"
        }
    }

    fun byId(id: String?): AppIconVariant? = variants.firstOrNull { it.id == id }

    /** Resolve a stored id, falling back to the default variant for null/unknown values. */
    fun variant(id: String?): AppIconVariant = byId(id) ?: default

    fun resolveId(id: String?): String = variant(id).id

    /**
     * Plan the PackageManager alias changes needed so that [desiredId]'s alias is the only
     * enabled catalog alias. Unknown [desiredId] falls back to the default variant.
     */
    fun switchPlan(desiredId: String?, enabledAliases: Set<String>): AliasSwitchPlan {
        val target = variant(desiredId)
        val others = variants.filter { it.id != target.id }.map { it.aliasClassName }
        val needsChange = target.aliasClassName !in enabledAliases || others.any { it in enabledAliases }
        return AliasSwitchPlan(
            targetVariantId = target.id,
            aliasToEnable = target.aliasClassName,
            aliasesToDisable = others,
            needsChange = needsChange,
        )
    }
}
