package de.hanseat.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.hanseat.app.accountantexport.AccountantExportScreen
import de.hanseat.app.backup.BackupScreen
import de.hanseat.app.legal.LegalInfoScreen
import de.hanseat.app.catalog.AttributeCategoriesScreen
import de.hanseat.app.catalog.AttributeOptionsScreen
import de.hanseat.app.catalog.CatalogHomeScreen
import de.hanseat.app.catalog.PriceTableEditScreen
import de.hanseat.app.catalog.PriceTableListScreen
import de.hanseat.app.catalog.ProductEditScreen
import de.hanseat.app.catalog.ProductListScreen
import de.hanseat.app.catalog.UnitsScreen
import de.hanseat.app.customers.CustomerEditScreen
import de.hanseat.app.customers.CustomerHistoryScreen
import de.hanseat.app.customers.CustomerListScreen
import de.hanseat.app.exportlog.ExportLogScreen
import de.hanseat.app.home.HomeScreen
import de.hanseat.app.invoices.InvoiceEditScreen
import de.hanseat.app.invoices.InvoiceListScreen
import de.hanseat.app.invoices.RetroactiveInvoiceEditScreen
import de.hanseat.app.kleinunternehmer.KleinunternehmerStatusScreen
import de.hanseat.app.offers.OfferEditScreen
import de.hanseat.app.offers.OfferListScreen
import de.hanseat.app.orders.OrderEditScreen
import de.hanseat.app.orders.OrderListScreen
import de.hanseat.app.practicedata.PracticeDataScreen
import de.hanseat.app.received.ReceivedInvoiceListScreen
import de.hanseat.app.settings.SettingsScreen

object Routes {
    const val HOME = "home"
    const val CUSTOMERS = "customers"
    const val CUSTOMER_EDIT = "customer_edit/{customerId}"
    const val CUSTOMER_HISTORY = "customer_history/{customerId}"
    const val INVOICES = "invoices"
    const val INVOICE_EDIT = "invoice_edit/{invoiceId}"
    const val RETROACTIVE_INVOICE_EDIT = "retroactive_invoice_edit"
    const val OFFERS = "offers"
    const val OFFER_EDIT = "offer_edit/{offerId}"
    const val ORDERS = "orders"
    const val ORDER_EDIT = "order_edit/{orderId}"
    const val RECEIVED_INVOICES = "received_invoices?importUri={importUri}"
    const val CATALOG = "catalog"
    const val UNITS = "units"
    const val ATTRIBUTE_CATEGORIES = "attribute_categories"
    const val ATTRIBUTE_OPTIONS = "attribute_options/{categoryId}"
    const val PRODUCTS = "products"
    const val PRODUCT_EDIT = "product_edit/{productId}"
    const val PRICE_TABLES = "price_tables"
    const val PRICE_TABLE_EDIT = "price_table_edit/{priceTableId}"
    const val PRACTICE_DATA = "practice_data"
    const val SETTINGS = "settings"
    const val KLEINUNTERNEHMER_STATUS = "kleinunternehmer_status"
    const val EXPORT_LOG = "export_log"
    const val BACKUP = "backup"
    const val ACCOUNTANT_EXPORT = "accountant_export"
    const val LEGAL_INFO = "legal_info"

    fun customerEdit(customerId: Long) = "customer_edit/$customerId"
    fun customerHistory(customerId: Long) = "customer_history/$customerId"
    fun invoiceEdit(invoiceId: Long) = "invoice_edit/$invoiceId"
    fun offerEdit(offerId: Long) = "offer_edit/$offerId"
    fun orderEdit(orderId: Long) = "order_edit/$orderId"
    fun attributeOptions(categoryId: Long) = "attribute_options/$categoryId"
    fun productEdit(productId: Long) = "product_edit/$productId"
    fun priceTableEdit(priceTableId: Long) = "price_table_edit/$priceTableId"

    /** [importUri] (if any) is percent-encoded so it survives as a single nav path segment. */
    fun receivedInvoices(importUri: String? = null): String {
        val encoded = importUri?.let { java.net.URLEncoder.encode(it, "UTF-8") }
        return if (encoded != null) "received_invoices?importUri=$encoded" else "received_invoices"
    }
}

@Composable
fun HanseatNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenCustomers = { navController.navigate(Routes.CUSTOMERS) },
                onAddCustomer = { navController.navigate(Routes.customerEdit(0)) },
                onOpenInvoices = { navController.navigate(Routes.INVOICES) },
                onAddInvoice = { navController.navigate(Routes.invoiceEdit(0)) },
                onOpenInvoice = { id -> navController.navigate(Routes.invoiceEdit(id)) },
                onOpenOffers = { navController.navigate(Routes.OFFERS) },
                onAddOffer = { navController.navigate(Routes.offerEdit(0)) },
                onOpenOffer = { id -> navController.navigate(Routes.offerEdit(id)) },
                onOpenOrders = { navController.navigate(Routes.ORDERS) },
                onAddOrder = { navController.navigate(Routes.orderEdit(0)) },
                onOpenOrder = { id -> navController.navigate(Routes.orderEdit(id)) },
                onOpenReceivedInvoices = { navController.navigate(Routes.RECEIVED_INVOICES) },
                onOpenCatalog = { navController.navigate(Routes.CATALOG) },
                onOpenPracticeData = { navController.navigate(Routes.PRACTICE_DATA) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenBackup = { navController.navigate(Routes.BACKUP) },
                onOpenAccountantExport = { navController.navigate(Routes.ACCOUNTANT_EXPORT) },
                onOpenKleinunternehmerStatus = { navController.navigate(Routes.KLEINUNTERNEHMER_STATUS) },
            )
        }
        composable(Routes.CUSTOMERS) {
            CustomerListScreen(
                onAddCustomer = { navController.navigate(Routes.customerEdit(0)) },
                onOpenCustomer = { id -> navController.navigate(Routes.customerEdit(id)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.CUSTOMER_EDIT) { backStackEntry ->
            val customerId = backStackEntry.arguments?.getString("customerId")?.toLongOrNull() ?: 0L
            CustomerEditScreen(
                customerId = customerId,
                onDone = { navController.popBackStack() },
                onOpenHistory = { id -> navController.navigate(Routes.customerHistory(id)) },
            )
        }
        composable(Routes.CUSTOMER_HISTORY) { backStackEntry ->
            val customerId = backStackEntry.arguments?.getString("customerId")?.toLongOrNull() ?: 0L
            CustomerHistoryScreen(
                customerId = customerId,
                onBack = { navController.popBackStack() },
                onOpenInvoice = { id -> navController.navigate(Routes.invoiceEdit(id)) },
            )
        }
        composable(Routes.INVOICES) {
            InvoiceListScreen(
                onAddInvoice = { navController.navigate(Routes.invoiceEdit(0)) },
                onOpenInvoice = { id -> navController.navigate(Routes.invoiceEdit(id)) },
                onAddRetroactiveInvoice = { navController.navigate(Routes.RETROACTIVE_INVOICE_EDIT) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.RETROACTIVE_INVOICE_EDIT) {
            RetroactiveInvoiceEditScreen(onDone = { navController.popBackStack() })
        }
        composable(Routes.INVOICE_EDIT) { backStackEntry ->
            val invoiceId = backStackEntry.arguments?.getString("invoiceId")?.toLongOrNull() ?: 0L
            InvoiceEditScreen(
                invoiceId = invoiceId,
                onDone = { navController.popBackStack() },
                onOpenInvoice = { id ->
                    navController.navigate(Routes.invoiceEdit(id)) {
                        popUpTo(Routes.INVOICE_EDIT) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.OFFERS) {
            OfferListScreen(
                onAddOffer = { navController.navigate(Routes.offerEdit(0)) },
                onOpenOffer = { id -> navController.navigate(Routes.offerEdit(id)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.OFFER_EDIT) { backStackEntry ->
            val offerId = backStackEntry.arguments?.getString("offerId")?.toLongOrNull() ?: 0L
            OfferEditScreen(
                offerId = offerId,
                onDone = { navController.popBackStack() },
                onOpenInvoice = { id -> navController.navigate(Routes.invoiceEdit(id)) },
            )
        }
        composable(Routes.ORDERS) {
            OrderListScreen(
                onAddOrder = { navController.navigate(Routes.orderEdit(0)) },
                onOpenOrder = { id -> navController.navigate(Routes.orderEdit(id)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.ORDER_EDIT) { backStackEntry ->
            val orderId = backStackEntry.arguments?.getString("orderId")?.toLongOrNull() ?: 0L
            OrderEditScreen(
                orderId = orderId,
                onDone = { navController.popBackStack() },
                onOpenInvoice = { id -> navController.navigate(Routes.invoiceEdit(id)) },
            )
        }
        composable(
            Routes.RECEIVED_INVOICES,
            arguments = listOf(navArgument("importUri") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { backStackEntry ->
            val importUriEncoded = backStackEntry.arguments?.getString("importUri")
            val importUri = importUriEncoded?.let { java.net.URLDecoder.decode(it, "UTF-8") }
            ReceivedInvoiceListScreen(importUri = importUri, onBack = { navController.popBackStack() })
        }
        composable(Routes.CATALOG) {
            CatalogHomeScreen(
                onOpenUnits = { navController.navigate(Routes.UNITS) },
                onOpenCategories = { navController.navigate(Routes.ATTRIBUTE_CATEGORIES) },
                onOpenProducts = { navController.navigate(Routes.PRODUCTS) },
                onOpenPriceTables = { navController.navigate(Routes.PRICE_TABLES) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.UNITS) {
            UnitsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.ATTRIBUTE_CATEGORIES) {
            AttributeCategoriesScreen(
                onOpenOptions = { categoryId -> navController.navigate(Routes.attributeOptions(categoryId)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.ATTRIBUTE_OPTIONS) { backStackEntry ->
            val categoryId = backStackEntry.arguments?.getString("categoryId")?.toLongOrNull() ?: 0L
            AttributeOptionsScreen(categoryId = categoryId, onBack = { navController.popBackStack() })
        }
        composable(Routes.PRODUCTS) {
            ProductListScreen(
                onAddProduct = { navController.navigate(Routes.productEdit(0)) },
                onOpenProduct = { id -> navController.navigate(Routes.productEdit(id)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.PRODUCT_EDIT) { backStackEntry ->
            val productId = backStackEntry.arguments?.getString("productId")?.toLongOrNull() ?: 0L
            ProductEditScreen(productId = productId, onDone = { navController.popBackStack() })
        }
        composable(Routes.PRICE_TABLES) {
            PriceTableListScreen(
                onAddPriceTable = { navController.navigate(Routes.priceTableEdit(0)) },
                onOpenPriceTable = { id -> navController.navigate(Routes.priceTableEdit(id)) },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.PRICE_TABLE_EDIT) { backStackEntry ->
            val priceTableId = backStackEntry.arguments?.getString("priceTableId")?.toLongOrNull() ?: 0L
            PriceTableEditScreen(priceTableId = priceTableId, onDone = { navController.popBackStack() })
        }
        composable(Routes.PRACTICE_DATA) {
            PracticeDataScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenBackup = { navController.navigate(Routes.BACKUP) },
                onOpenLegalInfo = { navController.navigate(Routes.LEGAL_INFO) },
            )
        }
        composable(Routes.KLEINUNTERNEHMER_STATUS) {
            KleinunternehmerStatusScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.EXPORT_LOG) {
            ExportLogScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.BACKUP) {
            BackupScreen(
                onBack = { navController.popBackStack() },
                onOpenExportLog = { navController.navigate(Routes.EXPORT_LOG) },
            )
        }
        composable(Routes.ACCOUNTANT_EXPORT) {
            AccountantExportScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.LEGAL_INFO) {
            LegalInfoScreen(onBack = { navController.popBackStack() })
        }
    }
}
