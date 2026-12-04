package app.homemanager.data.seed

import app.homemanager.data.model.Category
import app.homemanager.data.model.Property
import app.homemanager.data.model.PropertyKind
import app.homemanager.data.store.AppData

/** Port of BUILT_IN_CATEGORIES and emptyData() in src/data/seed.ts. Fixed ids so every device writes the same records. */
object BuiltIns {
    val categories = listOf(
        Category("cat-groceries", "Groceries", "بقالة", "cart", builtIn = true),
        Category("cat-utilities", "Utilities", "فواتير", "bolt", builtIn = true),
        Category("cat-maintenance", "Maintenance", "صيانة", "wrench", builtIn = true),
        Category("cat-fuel", "Fuel", "وقود", "fuel", builtIn = true),
        Category("cat-household", "Household supplies", "مستلزمات المنزل", "box", builtIn = true),
        Category("cat-dining", "Dining", "مطاعم", "utensils", builtIn = true),
        Category("cat-health", "Health", "صحة", "pulse", builtIn = true),
        Category("cat-kids", "Kids", "الأطفال", "smile", builtIn = true),
        Category("cat-subscriptions", "Subscriptions", "اشتراكات", "repeat", builtIn = true),
        Category("cat-garden", "Garden and farm", "الحديقة والمزرعة", "leaf", builtIn = true),
        Category("cat-projects", "Home projects", "مشاريع المنزل", "hammer", builtIn = true),
        Category("cat-other", "Other", "أخرى", "tag", builtIn = true),
    )

    /** A brand-new household: one Home property and the built-in categories. */
    fun emptyData(): AppData = AppData(
        properties = listOf(Property("prop-home", "", PropertyKind.home)),
        categories = categories,
    )
}
