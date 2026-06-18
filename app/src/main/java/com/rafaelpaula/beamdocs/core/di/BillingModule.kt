package com.rafaelpaula.beamdocs.core.di

import com.rafaelpaula.beamdocs.core.billing.LocalProAccessManager
import com.rafaelpaula.beamdocs.core.billing.LocalProEntitlementDebugController
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.billing.ProEntitlementDebugController
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BillingModule {

    @Binds
    @Singleton
    abstract fun bindProAccessManager(
        localProAccessManager: LocalProAccessManager
    ): ProAccessManager

    @Binds
    @Singleton
    abstract fun bindProEntitlementDebugController(
        localProEntitlementDebugController: LocalProEntitlementDebugController
    ): ProEntitlementDebugController
}
