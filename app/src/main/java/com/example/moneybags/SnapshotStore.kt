package com.example.moneybags

/** The same read/write boundary is used by SharedPreferences and isolated JVM tests. */
internal class SnapshotStore(
    private val read: () -> String?,
    private val write: (String) -> Boolean,
    private val archive: (String) -> Boolean
) {
    fun load(): BudgetLoadResult = try {
        BudgetCodec.load(read())
    } catch (error: Exception) {
        BudgetLoadResult.Failure(null, error.message ?: "Unable to read budget")
    }

    fun save(snapshot: BudgetSnapshot): Boolean {
        if (load() is BudgetLoadResult.Failure) return false
        return write(BudgetCodec.encode(snapshot))
    }

    fun reset(snapshot: BudgetSnapshot): Boolean {
        val replacement = BudgetCodec.encode(snapshot)
        val current = load()
        if (current is BudgetLoadResult.Failure) {
            val original = current.rawSnapshot ?: return false
            if (!archive(original)) return false
        }
        return write(replacement)
    }
}
