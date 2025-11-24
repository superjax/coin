package com.example.balancebuddy.services

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.services.sheets.v4.SheetsScopes

class GoogleAuthService(private val context: Context) {

    private val signInOptions = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestEmail()
        .requestScopes(Scope(SheetsScopes.SPREADSHEETS))
        .build()

    private val googleSignInClient: GoogleSignInClient =
        GoogleSignIn.getClient(context, signInOptions)

    fun getSignInIntent(): Intent {
        return googleSignInClient.signInIntent
    }

    fun getLastSignedInAccount(): GoogleSignInAccount? {
        return GoogleSignIn.getLastSignedInAccount(context)
    }

    fun isSignedIn(): Boolean {
        val account = getLastSignedInAccount()
        return account != null && GoogleSignIn.hasPermissions(
            account,
            Scope(SheetsScopes.SPREADSHEETS)
        )
    }

    fun signOut() {
        googleSignInClient.signOut()
    }

    companion object {
        const val RC_SIGN_IN = 9001
    }
}
