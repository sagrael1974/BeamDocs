package com.rafaelpaula.beamdocs.core.common

import androidx.annotation.StringRes

interface StringResourceProvider {
    fun getString(@StringRes resId: Int): String
    fun getString(@StringRes resId: Int, vararg formatArgs: Any): String
}
