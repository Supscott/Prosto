package com.jestk.browser.domain.model

/** The build that runs. [isUpdate]: it replaced an older one, so a fresh install is not told that it was updated. */
data class InstalledVersion(val name: String, val isUpdate: Boolean)
