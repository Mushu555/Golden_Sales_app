package com.goldensales.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.goldensales.app.data.AppContainer
import com.goldensales.app.ui.auth.AuthViewModel
import com.goldensales.app.ui.auth.LoginScreen
import com.goldensales.app.ui.auth.RegisterScreen
import com.goldensales.app.ui.auth.WelcomeScreen
import com.goldensales.app.ui.components.LoadingBox
import com.goldensales.app.ui.customers.CustomerDetailScreen
import com.goldensales.app.ui.customers.CustomerDetailViewModel
import com.goldensales.app.ui.customers.CustomersScreen
import com.goldensales.app.ui.customers.CustomersViewModel
import com.goldensales.app.ui.dashboard.DashboardScreen
import com.goldensales.app.ui.dashboard.DashboardViewModel
import com.goldensales.app.ui.more.DebtsScreen
import com.goldensales.app.ui.more.DebtsViewModel
import com.goldensales.app.ui.more.MoreScreen
import com.goldensales.app.ui.more.UsersScreen
import com.goldensales.app.ui.more.UsersViewModel
import com.goldensales.app.ui.products.ProductsScreen
import com.goldensales.app.ui.products.ProductsViewModel
import com.goldensales.app.ui.sales.NewSaleScreen
import com.goldensales.app.ui.sales.NewSaleViewModel
import com.goldensales.app.ui.sales.SaleDetailScreen
import com.goldensales.app.ui.sales.SaleDetailViewModel
import com.goldensales.app.ui.sales.SalesScreen
import com.goldensales.app.ui.sales.SalesViewModel
import kotlinx.coroutines.launch

private object Routes {
    const val WELCOME = "welcome"
    const val LOGIN = "login"
    const val REGISTER = "register"

    const val DASHBOARD = "dashboard"
    const val PRODUCTS = "products"
    const val CUSTOMERS = "customers"
    const val SALES = "sales"
    const val MORE = "more"

    const val CUSTOMER = "customer/{id}"
    const val SALE = "sale/{id}"
    const val NEW_SALE = "new-sale?customerId={customerId}"
    const val DEBTS = "debts"
    const val USERS = "users"

    fun customer(id: Long) = "customer/$id"
    fun sale(id: Long) = "sale/$id"
    fun newSale(customerId: Long? = null) = if (customerId == null) "new-sale" else "new-sale?customerId=$customerId"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.DASHBOARD, "Home", Icons.Filled.Home),
    Tab(Routes.SALES, "Sales", Icons.AutoMirrored.Filled.List),
    Tab(Routes.PRODUCTS, "Products", Icons.Filled.ShoppingCart),
    Tab(Routes.CUSTOMERS, "Customers", Icons.Filled.Person),
    Tab(Routes.MORE, "More", Icons.Filled.Menu),
)

@Composable
fun GoldenSalesApp(container: AppContainer) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val session by container.sessionStore.session.collectAsStateWithLifecycle()
    var startRoute by remember { mutableStateOf<String?>(null) }

    // Decide where to start once the saved session has been read from disk.
    LaunchedEffect(Unit) {
        val saved = container.sessionStore.load()
        startRoute = if (saved != null && !saved.isExpired) {
            Routes.DASHBOARD
        } else {
            if (saved != null) container.signOut()
            Routes.WELCOME
        }
    }

    // Any 401 from the backend sends the user back to sign in.
    LaunchedEffect(Unit) {
        container.sessionExpired.collect { navController.resetTo(Routes.LOGIN) }
    }

    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showTabs = tabs.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showTabs) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        val start = startRoute
        if (start == null) {
            LoadingBox(Modifier.padding(innerPadding))
            return@Scaffold
        }

        val user = session?.user
        val isAdmin = user?.isAdmin == true

        NavHost(
            navController = navController,
            startDestination = start,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
        ) {
            // ----- Signed out -----
            composable(Routes.WELCOME) {
                WelcomeScreen(onGetStartedClick = { navController.navigate(Routes.LOGIN) })
            }
            composable(Routes.LOGIN) {
                val vm: AuthViewModel = hiltViewModel()
                LoginScreen(
                    viewModel = vm,
                    onLoggedIn = { navController.resetTo(Routes.DASHBOARD) },
                    onRegisterClick = { navController.navigate(Routes.REGISTER) },
                )
            }
            composable(Routes.REGISTER) {
                val vm: AuthViewModel = hiltViewModel()
                RegisterScreen(
                    viewModel = vm,
                    onRegistered = { navController.resetTo(Routes.DASHBOARD) },
                    onBackClick = { navController.popBackStack() },
                )
            }

            // ----- Signed in: tabs -----
            composable(Routes.DASHBOARD) {
                if (user == null) return@composable
                val vm: DashboardViewModel = hiltViewModel()
                DashboardScreen(
                    viewModel = vm,
                    user = user,
                    onNewSale = { navController.navigate(Routes.newSale()) },
                    onDebtsClick = { navController.navigate(Routes.DEBTS) },
                )
            }
            composable(Routes.SALES) {
                val vm: SalesViewModel = hiltViewModel()
                SalesScreen(
                    viewModel = vm,
                    isAdmin = isAdmin,
                    onSaleClick = { navController.navigate(Routes.sale(it)) },
                    onNewSale = { navController.navigate(Routes.newSale()) },
                )
            }
            composable(Routes.PRODUCTS) {
                val vm: ProductsViewModel = hiltViewModel()
                ProductsScreen(viewModel = vm, isAdmin = isAdmin)
            }
            composable(Routes.CUSTOMERS) {
                val vm: CustomersViewModel = hiltViewModel()
                CustomersScreen(
                    viewModel = vm,
                    isAdmin = isAdmin,
                    onCustomerClick = { navController.navigate(Routes.customer(it)) },
                )
            }
            composable(Routes.MORE) {
                if (user == null) return@composable
                MoreScreen(
                    user = user,
                    onDebtsClick = { navController.navigate(Routes.DEBTS) },
                    onUsersClick = { navController.navigate(Routes.USERS) },
                    onSignOut = {
                        scope.launch {
                            container.signOut()
                            navController.resetTo(Routes.LOGIN)
                        }
                    },
                )
            }

            // ----- Signed in: detail screens -----
            composable(Routes.CUSTOMER, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                val vm: CustomerDetailViewModel = hiltViewModel()
                CustomerDetailScreen(
                    viewModel = vm,
                    isAdmin = isAdmin,
                    onBack = { navController.popBackStack() },
                    onSaleClick = { navController.navigate(Routes.sale(it)) },
                    onNewSale = { navController.navigate(Routes.newSale(it)) },
                )
            }
            composable(Routes.SALE, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                val vm: SaleDetailViewModel = hiltViewModel()
                SaleDetailScreen(
                    viewModel = vm,
                    isAdmin = isAdmin,
                    onBack = { navController.popBackStack() },
                    onCustomerClick = { navController.navigate(Routes.customer(it)) },
                )
            }
            composable(
                Routes.NEW_SALE,
                arguments = listOf(navArgument("customerId") { type = NavType.LongType; defaultValue = -1L }),
            ) {
                val vm: NewSaleViewModel = hiltViewModel()
                NewSaleScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onCreated = { saleId ->
                        navController.navigate(Routes.sale(saleId)) {
                            popUpTo(Routes.NEW_SALE) { inclusive = true }
                        }
                    },
                )
            }
            composable(Routes.DEBTS) {
                val vm: DebtsViewModel = hiltViewModel()
                DebtsScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onCustomerClick = { navController.navigate(Routes.customer(it)) },
                )
            }
            composable(Routes.USERS) {
                if (user == null) return@composable
                val vm: UsersViewModel = hiltViewModel()
                UsersScreen(viewModel = vm, currentUserId = user.id, onBack = { navController.popBackStack() })
            }
        }
    }
}

/** Clears the whole back stack and shows [route]. */
private fun NavHostController.resetTo(route: String) {
    navigate(route) {
        popUpTo(graph.id) { inclusive = true }
        launchSingleTop = true
    }
}
