package com.example.balancebuddy

import android.content.Intent
import android.os.Bundle
import com.google.android.material.snackbar.Snackbar
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.findNavController
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import android.view.Menu
import android.view.MenuItem
import com.example.balancebuddy.databinding.ActivityMainBinding
import com.example.balancebuddy.services.GoogleAuthService
import com.example.balancebuddy.ui.MainViewModel
import com.example.balancebuddy.services.DataRepository
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var appBarConfiguration: AppBarConfiguration
    private lateinit var binding: ActivityMainBinding
    private lateinit var authService: GoogleAuthService
    private lateinit var viewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)

        val navController = findNavController(R.id.nav_host_fragment_content_main)
        appBarConfiguration = AppBarConfiguration(navController.graph)
        setupActionBarWithNavController(navController, appBarConfiguration)

        authService = GoogleAuthService(this)
        val repository = DataRepository(this)
        viewModel = ViewModelProvider(
            this,
            MainViewModel.Factory(repository)
        )[MainViewModel::class.java]

        // Check if signed in, if not, sign in
        if (!authService.isSignedIn()) {
            startActivityForResult(authService.getSignInIntent(), GoogleAuthService.RC_SIGN_IN)
        } else {
            initializeData()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == GoogleAuthService.RC_SIGN_IN) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            try {
                task.getResult(ApiException::class.java)
                initializeData()
            } catch (e: ApiException) {
                Snackbar.make(
                    binding.root,
                    "Sign in failed: ${e.message}.  Call James to add yourself to the list.",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun initializeData() {
        lifecycleScope.launch {
            val success = viewModel.initialize()
            if (!success) {
                Snackbar.make(
                    binding.root,
                    "Failed to initialize data",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_allowance_day -> {
                showAllowanceDayDialog()
                true
            }
            R.id.action_view_spreadsheet -> {
                viewModel.openSpreadsheet(this)
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showAllowanceDayDialog() {
        val days = resources.getStringArray(R.array.allowance_days)
        val currentSelection = when (viewModel.appConfig.value.allowanceDayOfWeek) {
            null -> 0
            else -> viewModel.appConfig.value.allowanceDayOfWeek ?: 0
        }

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Allowance Day")
            .setSingleChoiceItems(days, currentSelection) { dialog, which ->
                val dayOfWeek = if (which == 0) null else which
                viewModel.updateAllowanceDayOfWeek(dayOfWeek)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onSupportNavigateUp(): Boolean {
        val navController = findNavController(R.id.nav_host_fragment_content_main)
        return navController.navigateUp(appBarConfiguration)
                || super.onSupportNavigateUp()
    }
}