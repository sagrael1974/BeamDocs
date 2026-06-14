package com.rafaelpaula.beamdocs.core.platform

import androidx.annotation.StringRes

interface StringResourceProvider {
    fun getString(@StringRes resId: Int): String
    fun getString(@StringRes resId: Int, vararg formatArgs: Any): String
}
