package com.skytower.tycoon.hq

import androidx.compose.ui.graphics.Color

enum class Department(
    val label: String,
    val shortLabel: String,
    val accentColor: Color,
    val badgeBgColor: Color,
) {
    BUILDING(
        label = "Building",
        shortLabel = "BUILD",
        accentColor = Color(0xFFF97316),
        badgeBgColor = Color(0xFF7C2D12),
    ),
    SALES(
        label = "Sales",
        shortLabel = "SALES",
        accentColor = Color(0xFFFACC15),
        badgeBgColor = Color(0xFF713F12),
    ),
    SERVICE(
        label = "Service",
        shortLabel = "SERV",
        accentColor = Color(0xFF22C55E),
        badgeBgColor = Color(0xFF14532D),
    ),
    IT(
        label = "IT",
        shortLabel = "IT",
        accentColor = Color(0xFF38BDF8),
        badgeBgColor = Color(0xFF0C4A6E),
    ),
}

enum class ManagerRarity(
    val label: String,
    val multiplier: Float,
    val borderColor: Color,
    val glowColor: Color,
    val spareXpValue: Int,
) {
    COMMON(
        label = "Common",
        multiplier = 1.0f,
        borderColor = Color(0xFF94A3B8),
        glowColor = Color(0xFFCBD5E1),
        spareXpValue = 50,
    ),
    RARE(
        label = "Rare",
        multiplier = 1.35f,
        borderColor = Color(0xFF38BDF8),
        glowColor = Color(0xFF7DD3FC),
        spareXpValue = 100,
    ),
    EPIC(
        label = "Epic",
        multiplier = 1.75f,
        borderColor = Color(0xFFA855F7),
        glowColor = Color(0xFFD8B4FE),
        spareXpValue = 180,
    ),
    LEGENDARY(
        label = "Legendary",
        multiplier = 2.4f,
        borderColor = Color(0xFFFACC15),
        glowColor = Color(0xFFFEF08A),
        spareXpValue = 320,
    ),
}

enum class ManagerStatType(
    val displayLabel: String,
    val isReduction: Boolean,
) {
    BUILD_TIME("Build Time", isReduction = true),
    BUILD_COST_TIME("Build Cost & Time", isReduction = true),
    OFFICE_FOOD_INCOME("Office & Food Income", isReduction = false),
    ALL_PROFIT("All Profit", isReduction = false),
    UTILITY_AND_TECH("Power/Water & Tech Profit", isReduction = false),
    OFFICE_SERVER_EFFICIENCY("Office & Server Efficiency", isReduction = false),
    GLOBAL_AUTOMATION_PROFIT("Global Automation & Profit", isReduction = false),
}

data class ManagerDefinition(
    val id: String,
    val name: String,
    val department: Department,
    val rarity: ManagerRarity,
    val portraitAssetId: String,
    val baseStatPercent: Float,
    val statType: ManagerStatType,
    val description: String,
) {
    fun statPercentAtLevel(level: Int): Float {
        val lv = level.coerceAtLeast(1)
        return baseStatPercent * (1f + (lv - 1) * 0.35f)
    }

    fun formatStatAtLevel(level: Int): String {
        val value = statPercentAtLevel(level)
        val rounded = if (value % 1f == 0f) value.toInt().toString() else String.format(java.util.Locale.US, "%.1f", value)
        val sign = if (statType.isReduction) "-" else "+"
        return "$sign$rounded%"
    }
}

data class OwnedManager(
    val instanceId: String,
    val definitionId: String,
    val level: Int = 1,
    val currentXp: Int = 0,
    val isAssigned: Boolean = false,
) {
    val xpNeededForNextLevel: Int
        get() = level.coerceAtLeast(1) * 50
}

/**
 * Aggregated live tower multipliers produced by the 4 active HQ department slots.
 */
data class HqTotalBonuses(
    val buildTimeReductionPct: Float = 0f,
    val buildCostReductionPct: Float = 0f,
    val officeFoodIncomeBonusPct: Float = 0f,
    val allProfitBonusPct: Float = 0f,
    val utilitySavingsPct: Float = 0f,
    val itEfficiencyBonusPct: Float = 0f,
    val globalAutomationBonusPct: Float = 0f,
) {
    /** Total global profit multiplier applied to Sky Tower economy ticks. */
    val overallIncomeMultiplier: Double
        get() = 1.0 + (allProfitBonusPct + globalAutomationBonusPct + officeFoodIncomeBonusPct * 0.5f + itEfficiencyBonusPct * 0.4f) / 100.0
}

enum class HqTutorialStep {
    NONE,
    TAP_RESERVE_MANAGER,
    EXPLAIN_SPARE_XP,
    PERFORM_FIRST_UPGRADE,
    DONE,
}

/**
 * Complete sample roster spanning all 4 departments: Building, Sales, Service, and IT.
 */
object ManagerRoster {
    val all: List<ManagerDefinition> = listOf(
        // ── BUILDING ──
        ManagerDefinition(
            id = "site_engineer",
            name = "Site Engineer",
            department = Department.BUILDING,
            rarity = ManagerRarity.COMMON,
            portraitAssetId = "mgr_site_engineer",
            baseStatPercent = 4f,
            statType = ManagerStatType.BUILD_TIME,
            description = "Speeds up room and floor construction times.",
        ),
        ManagerDefinition(
            id = "lead_architect",
            name = "Lead Architect",
            department = Department.BUILDING,
            rarity = ManagerRarity.RARE,
            portraitAssetId = "mgr_lead_architect",
            baseStatPercent = 8f,
            statType = ManagerStatType.BUILD_COST_TIME,
            description = "Reduces both construction cost and duration.",
        ),
        ManagerDefinition(
            id = "master_foreman",
            name = "Master Foreman",
            department = Department.BUILDING,
            rarity = ManagerRarity.EPIC,
            portraitAssetId = "mgr_master_foreman",
            baseStatPercent = 14f,
            statType = ManagerStatType.BUILD_COST_TIME,
            description = "Elite steelworks planner slashing tower expansion times.",
        ),

        // ── SALES ──
        ManagerDefinition(
            id = "penthouse_agent",
            name = "Penthouse Agent",
            department = Department.SALES,
            rarity = ManagerRarity.COMMON,
            portraitAssetId = "mgr_penthouse_agent",
            baseStatPercent = 4f,
            statType = ManagerStatType.OFFICE_FOOD_INCOME,
            description = "Boosts Office and Food tenant revenue across the tower.",
        ),
        ManagerDefinition(
            id = "vp_of_sales",
            name = "VP of Sales",
            department = Department.SALES,
            rarity = ManagerRarity.RARE,
            portraitAssetId = "mgr_vp_of_sales",
            baseStatPercent = 9f,
            statType = ManagerStatType.OFFICE_FOOD_INCOME,
            description = "Negotiates premium commercial leases and dining deals.",
        ),
        ManagerDefinition(
            id = "deal_closer",
            name = "Deal Closer",
            department = Department.SALES,
            rarity = ManagerRarity.LEGENDARY,
            portraitAssetId = "mgr_deal_closer",
            baseStatPercent = 18f,
            statType = ManagerStatType.OFFICE_FOOD_INCOME,
            description = "Legendary rainmaker who supercharges commercial income.",
        ),

        // ── SERVICE ──
        ManagerDefinition(
            id = "accountant",
            name = "Accountant",
            department = Department.SERVICE,
            rarity = ManagerRarity.COMMON,
            portraitAssetId = "mgr_accountant",
            baseStatPercent = 3f,
            statType = ManagerStatType.ALL_PROFIT,
            description = "Optimizes books to raise All Profit tower-wide.",
        ),
        ManagerDefinition(
            id = "concierge",
            name = "Concierge",
            department = Department.SERVICE,
            rarity = ManagerRarity.COMMON,
            portraitAssetId = "mgr_concierge",
            baseStatPercent = 3f,
            statType = ManagerStatType.ALL_PROFIT,
            description = "Five-star hospitality lifting All Profit across every floor.",
        ),
        ManagerDefinition(
            id = "luxury_director",
            name = "Luxury Director",
            department = Department.SERVICE,
            rarity = ManagerRarity.EPIC,
            portraitAssetId = "mgr_luxury_director",
            baseStatPercent = 11f,
            statType = ManagerStatType.ALL_PROFIT,
            description = "Transforms every floor into a five-star prestige destination.",
        ),

        // ── IT (NEW DEPARTMENT) ──
        ManagerDefinition(
            id = "helpdesk_tech",
            name = "Helpdesk Tech",
            department = Department.IT,
            rarity = ManagerRarity.COMMON,
            portraitAssetId = "mgr_helpdesk_tech",
            baseStatPercent = 5f,
            statType = ManagerStatType.UTILITY_AND_TECH,
            description = "Cuts Power/Water usage by 5% and lifts Tech profit by +3%.",
        ),
        ManagerDefinition(
            id = "devops_lead",
            name = "DevOps Lead",
            department = Department.IT,
            rarity = ManagerRarity.RARE,
            portraitAssetId = "mgr_devops_lead",
            baseStatPercent = 8f,
            statType = ManagerStatType.OFFICE_SERVER_EFFICIENCY,
            description = "Boosts Office and Server room efficiency across the stack.",
        ),
        ManagerDefinition(
            id = "cybersecurity_chief",
            name = "Cybersecurity Chief",
            department = Department.IT,
            rarity = ManagerRarity.EPIC,
            portraitAssetId = "mgr_cybersecurity_chief",
            baseStatPercent = 12f,
            statType = ManagerStatType.OFFICE_SERVER_EFFICIENCY,
            description = "Hardens skyscraper networks for peak enterprise uptime.",
        ),
        ManagerDefinition(
            id = "ai_architect",
            name = "AI Architect",
            department = Department.IT,
            rarity = ManagerRarity.LEGENDARY,
            portraitAssetId = "mgr_ai_architect",
            baseStatPercent = 15f,
            statType = ManagerStatType.GLOBAL_AUTOMATION_PROFIT,
            description = "Orchestrates smart-building automation for +15% Global Profit.",
        ),
    )

    private val byId: Map<String, ManagerDefinition> = all.associateBy { it.id }

    fun get(id: String): ManagerDefinition = byId[id] ?: all.first()
    fun find(id: String): ManagerDefinition? = byId[id]
    fun byRarity(rarity: ManagerRarity): List<ManagerDefinition> = all.filter { it.rarity == rarity }
}
