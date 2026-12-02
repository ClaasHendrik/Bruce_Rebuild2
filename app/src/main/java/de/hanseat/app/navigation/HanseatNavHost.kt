package de.hanseat.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import de.hanseat.app.customers.CustomerEditScreen
import de.hanseat.app.customers.CustomerListScreen
import de.hanseat.app.home.HomeScreen
import de.hanseat.app.invoices.InvoiceEditScreen
import de.hanseat.app.invoices.InvoiceListScreen
import de.hanseat.app.offers.OfferEditScreen
import de.hanseat.app.offers.OfferListScreen

object Routes {
    const val HOME = "home"
    const val CUSTOMERS = "customers"
    const val CUSTOMER_EDIT = "customer_edit/{customerId}"
    const val INVOICES = "invoices"
    const val INVOICE_EDIT = "invoice_edit/{invoiceId}"
    const val OFFERS = "offers"
    const val OFFER_EDIT = "offer_edit/{offerId}"

    fun customerEdit(customerId: Long) = "customer_edit/$customerId"
    fun invoiceEdit(invoiceId: Long) = "invoice_edit/$invoiceId"
    fun offerEdit(offerId: Long) = "offer_edit/$offerId"
}

@Composable
fun HanseatNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenCustomers = { navController.navigate(Routes.CUSTOMERS) },
                onOpenInvoices = { navController.navigate(Routes.INVOICES) },
                onOpenOffers = { navController.navigate(Routes.OFFERS) },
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
            )
        }
        composable(Routes.INVOICES) {
            InvoiceListScreen(
                onAddInvoice = { navController.navigate(Routes.invoiceEdit(0)) },
                onOpenInvoice = { id -> navController.navigate(Routes.invoiceEdit(id)) },
                onBack = { navController.popBackStack() },
            )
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
    }
}
