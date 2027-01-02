package top.kagg886.pmf.ui.route.main.search

import top.kagg886.pixko.User
import top.kagg886.pixko.module.search.searchUser
import top.kagg886.pmf.ui.util.AuthorFetchViewModel
import top.kagg886.pmf.ui.util.MergedSearch
import top.kagg886.pmf.ui.util.flowOf
import top.kagg886.pmf.ui.util.page

/** Users found by any of [names]. */
class SearchResultUserModel(private val names: List<String>) : AuthorFetchViewModel() {
    private var merged: MergedSearch<User>? = null

    override fun source() = flowOf(20) { params ->
        params.page { i ->
            if (names.size <= 1) {
                search(names.firstOrNull().orEmpty(), i)
            } else {
                (merged.takeIf { i > 1 } ?: start().also { merged = it }).next(20)
            }
        }
    }

    private fun start() = MergedSearch<User>(names.map { name -> { page: Int -> search(name, page) } }, id = { it.id })

    private suspend fun search(name: String, page: Int): List<User> = client.searchUser(keyword = name, page = page)
}
