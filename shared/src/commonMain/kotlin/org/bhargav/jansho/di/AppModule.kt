package org.bhargav.jansho.di

import org.bhargav.jansho.analytics.Analytics
import org.bhargav.jansho.analytics.createAnalytics
import org.bhargav.jansho.crash.CrashReporter
import org.bhargav.jansho.crash.createCrashReporter
import org.bhargav.jansho.data.auth.LocalAuthRepository
import org.bhargav.jansho.data.db.ShopRepository
import org.bhargav.jansho.data.db.createShopRepository
import org.bhargav.jansho.data.local.AppPreferences
import org.bhargav.jansho.data.local.SessionStore
import org.bhargav.jansho.data.local.createSessionStore
import org.bhargav.jansho.data.sync.OfflineOrderSync
import org.bhargav.jansho.data.sync.OrderSyncSignal
import org.bhargav.jansho.data.sync.SyncingShopRepository
import org.bhargav.jansho.domain.auth.AuthRepository
import org.bhargav.jansho.domain.auth.LoginUseCase
import org.bhargav.jansho.domain.auth.ObserveSessionUseCase
import org.bhargav.jansho.feature.catalog.ProductTaxonomyStore
import org.bhargav.jansho.feature.dashboard.DashboardViewModel
import org.bhargav.jansho.feature.profile.ShopProfileViewModel
import org.bhargav.jansho.feature.profile.ShopRidersViewModel
import org.bhargav.jansho.feature.inventory.AddEditInventoryViewModel
import org.bhargav.jansho.feature.inventory.InventoryListViewModel
import org.bhargav.jansho.feature.inventory.DeletedProductsViewModel
import org.bhargav.jansho.feature.register.ShopRegistrationViewModel
import org.bhargav.jansho.feature.inventory.CategoryOrderViewModel
import org.bhargav.jansho.feature.inventory.MasterCatalogViewModel
import org.bhargav.jansho.feature.inventory.ShopSheetImportViewModel
import org.bhargav.jansho.feature.inventory.InventoryProductDetailViewModel
import org.bhargav.jansho.feature.udhaar.BorrowerDetailViewModel
import org.bhargav.jansho.feature.udhaar.BorrowerProfileUploader
import org.bhargav.jansho.feature.udhaar.BorrowersViewModel
import org.bhargav.jansho.feature.udhaar.MyCreditShopViewModel
import org.bhargav.jansho.feature.udhaar.MyCreditViewModel
import org.bhargav.jansho.feature.inventory.StockRequestViewModel
import org.bhargav.jansho.feature.inventory.SuppliersViewModel
import org.bhargav.jansho.feature.login.LoginViewModel
import org.bhargav.jansho.feature.login.ForgotPasswordViewModel
import org.bhargav.jansho.feature.login.ChangePasswordViewModel
import org.bhargav.jansho.feature.order.OrderEditorViewModel
import org.bhargav.jansho.feature.subscription.CommissionDayViewModel
import org.bhargav.jansho.feature.subscription.SubscriptionViewModel
import org.bhargav.jansho.feature.order.OrdersWorkspaceViewModel
import org.bhargav.jansho.feature.settings.SettingsViewModel
import org.bhargav.jansho.feature.language.LanguageOnboardingViewModel
import org.bhargav.jansho.feature.splash.SplashViewModel
import org.bhargav.jansho.api.ApiRuntime
import org.bhargav.jansho.api.KtorJanshoApi
import org.bhargav.jansho.api.JanshoApi
import org.bhargav.jansho.api.createPlatformHttpClient
import org.bhargav.jansho.feature.delivery.PartnerEarningsViewModel
import org.bhargav.jansho.feature.delivery.PartnerHomeViewModel
import org.bhargav.jansho.feature.delivery.PartnerJobViewModel
import org.bhargav.jansho.feature.delivery.PartnerLoginViewModel
import org.bhargav.jansho.feature.delivery.PartnerRegisterViewModel
import org.bhargav.jansho.feature.order.CustomerRatingsViewModel
import org.bhargav.jansho.feature.order.OnlineOrdersViewModel
import org.bhargav.jansho.feature.user.AccountViewModel
import org.bhargav.jansho.feature.user.CartStore
import org.bhargav.jansho.feature.user.CartViewModel
import org.bhargav.jansho.feature.user.CheckoutViewModel
import org.bhargav.jansho.feature.user.MarketViewModel
import org.bhargav.jansho.feature.user.OrderDetailsViewModel
import org.bhargav.jansho.feature.user.PaymentStatusViewModel
import org.bhargav.jansho.feature.user.PhoneAuthViewModel
import org.bhargav.jansho.feature.user.AddressViewModel
import org.bhargav.jansho.feature.user.ShopCatalogViewModel
import org.bhargav.jansho.feature.user.ShopOffersViewModel
import org.bhargav.jansho.feature.user.CategoryProductsViewModel
import org.bhargav.jansho.feature.user.ProductDetailViewModel
import org.bhargav.jansho.feature.user.ThankYouViewModel
import org.bhargav.jansho.feature.user.UserSettingsViewModel
import org.bhargav.jansho.feature.user.MoreViewModel
import org.bhargav.jansho.feature.user.SpendDetailsViewModel
import org.bhargav.jansho.feature.user.SpendReportViewModel
import org.bhargav.jansho.feature.printer.PrinterSettingsViewModel
import org.bhargav.jansho.feature.reports.ReportsViewModel
import org.bhargav.jansho.feature.reports.SalesDrillViewModel
import org.bhargav.jansho.platform.PartnerLocationTracker
import org.bhargav.jansho.printer.PrinterSettingsStore
import org.bhargav.jansho.printing.PosPrintService
import org.bhargav.jansho.printing.SessionPrinterSettingsStore
import org.bhargav.jansho.notification.DedupingNotificationGateway
import org.bhargav.jansho.notification.NotificationGateway
import org.bhargav.jansho.notification.WeatherAdvisor
import org.bhargav.jansho.notification.PartnerOfferSocket
import org.bhargav.jansho.notification.PushMessageHandler
import org.bhargav.jansho.notification.PushRegistrar
import org.bhargav.jansho.notification.AppInstallReporter
import org.bhargav.jansho.feature.support.IssueReportViewModel
import org.bhargav.jansho.notification.ShopNotifier
import org.bhargav.jansho.notification.createNotificationGateway
import org.bhargav.jansho.voice.SpeechToText
import org.bhargav.jansho.voice.createSpeechToText
import org.bhargav.jansho.voice.TextToSpeech
import org.bhargav.jansho.voice.createTextToSpeech
import org.bhargav.jansho.feature.search.GlobalSearchViewModel
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

val appModule = module {
    single<Analytics> { createAnalytics() }
    single<CrashReporter> { createCrashReporter() }
    single<NotificationGateway> { DedupingNotificationGateway(createNotificationGateway()) }
    singleOf(::ShopNotifier)
    singleOf(::PushRegistrar)
    singleOf(::AppInstallReporter)
    singleOf(::PushMessageHandler)
    singleOf(::PartnerOfferSocket)
    singleOf(::PartnerLocationTracker)
    single<SpeechToText> { createSpeechToText() }
    single<TextToSpeech> { createTextToSpeech() }

    single<SessionStore> { createSessionStore() }
    single { OrderSyncSignal() }
    single<ShopRepository> { SyncingShopRepository(createShopRepository(), get()) }
    singleOf(::OfflineOrderSync)
    single { AppPreferences(get()) }
    singleOf(::WeatherAdvisor)
    single { CartStore(get()) }
    single<PrinterSettingsStore> { SessionPrinterSettingsStore(get()) }
    singleOf(::PosPrintService)
    singleOf(::BorrowerProfileUploader)
    single<JanshoApi> { KtorJanshoApi(createPlatformHttpClient(), ApiRuntime.baseUrl, get()) }
    single { ProductTaxonomyStore(get()) }

    singleOf(::LocalAuthRepository) bind AuthRepository::class

    factoryOf(::LoginUseCase)
    factoryOf(::ObserveSessionUseCase)

    viewModelOf(::SplashViewModel)
    viewModelOf(::LanguageOnboardingViewModel)
    viewModelOf(::LoginViewModel)
    viewModelOf(::ForgotPasswordViewModel)
    viewModelOf(::ChangePasswordViewModel)
    viewModelOf(::DashboardViewModel)
    viewModelOf(::AddEditInventoryViewModel)
    viewModelOf(::InventoryListViewModel)
    viewModelOf(::DeletedProductsViewModel)
    viewModelOf(::ShopRegistrationViewModel)
    viewModelOf(::CategoryOrderViewModel)
    viewModelOf(::ShopSheetImportViewModel)
    viewModelOf(::InventoryProductDetailViewModel)
    viewModelOf(::StockRequestViewModel)
    viewModelOf(::MasterCatalogViewModel)
    viewModelOf(::SuppliersViewModel)
    viewModelOf(::GlobalSearchViewModel)
    viewModelOf(::OrderEditorViewModel)
    viewModelOf(::SubscriptionViewModel)
    viewModelOf(::CommissionDayViewModel)
    viewModelOf(::OrdersWorkspaceViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::PhoneAuthViewModel)
    viewModelOf(::AddressViewModel)
    viewModelOf(::MarketViewModel)
    viewModelOf(::AccountViewModel)
    viewModelOf(::UserSettingsViewModel)
    viewModelOf(::MoreViewModel)
    viewModelOf(::SpendReportViewModel)
    viewModelOf(::SpendDetailsViewModel)
    viewModelOf(::ShopCatalogViewModel)
    viewModelOf(::ShopOffersViewModel)
    viewModel { CategoryProductsViewModel(get()) }
    viewModelOf(::ProductDetailViewModel)
    viewModelOf(::CartViewModel)
    viewModelOf(::CheckoutViewModel)
    viewModelOf(::ThankYouViewModel)
    viewModelOf(::OrderDetailsViewModel)
    viewModelOf(::PaymentStatusViewModel)
    viewModelOf(::PartnerLoginViewModel)
    viewModelOf(::PartnerRegisterViewModel)
    viewModelOf(::PartnerHomeViewModel)
    viewModelOf(::PartnerJobViewModel)
    viewModelOf(::PartnerEarningsViewModel)
    viewModelOf(::OnlineOrdersViewModel)
    viewModelOf(::CustomerRatingsViewModel)
    viewModelOf(::PrinterSettingsViewModel)
    viewModelOf(::ReportsViewModel)
    viewModelOf(::SalesDrillViewModel)
    viewModelOf(::ShopProfileViewModel)
    viewModelOf(::ShopRidersViewModel)
    viewModelOf(::IssueReportViewModel)
    viewModelOf(::BorrowersViewModel)
    viewModel { (phone: String) -> BorrowerDetailViewModel(phone, get(), get(), get()) }
    viewModelOf(::MyCreditViewModel)
    viewModel { (orderId: String, online: Boolean) ->
        org.bhargav.jansho.feature.reports.ShopOrderDetailViewModel(orderId, online, get(), get())
    }
    viewModel { (account: org.bhargav.jansho.feature.account.ClosableAccount) ->
        org.bhargav.jansho.feature.account.AccountClosureViewModel(account, get())
    }
    viewModel { (shopId: String) -> MyCreditShopViewModel(shopId, get()) }
}
