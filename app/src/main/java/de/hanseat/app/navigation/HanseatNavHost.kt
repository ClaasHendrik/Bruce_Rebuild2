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

object Routes {
    const val HOME = "home"
    const val CUSTOMERS = "customers"
    const val CUSTOMER_EDIT = "customer_edit/{customerId}"
    const val INVOICES = "invoices"
    const val INVOICE_EDIT = "invoice_edit/{invoiceId}"

    fun customerEdit(customerId: Long) = "customer_edit/$customerId"
    fun invoiceEdit(invoiceId: Long) = "invoice_edit/$invoiceId"
}

@Composable
fun HanseatNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenCustomers = { navController.navigate(Routes.CUSTOMERS) },
                onOpenInvoices = { navController.navigate(Routes.INVOICES) },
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
    }
}
