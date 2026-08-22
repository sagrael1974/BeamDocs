package com.rafaelpaula.beamdocs.core.common

import android.content.Context
import com.rafaelpaula.beamdocs.core.platform.StringResourceProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StringResourceProviderImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : StringResourceProvider {

    override fun getString(resId: Int): String {
        return context.getString(resId)
    }

    override fun getString(resId: Int, vararg formatArgs: Any): String {
        return context.getString(resId, *formatArgs)
    }
}
