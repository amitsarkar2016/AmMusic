package com.codetaker.ammusic.extensions

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment

fun AppCompatActivity.showToast(message: String) {
    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}

fun AppCompatActivity.replaceFragment(
    fragment: Fragment,
    containerId: Int,
    addToBackStack: Boolean,
    data: Bundle? = null,
) {
    val transaction = supportFragmentManager.beginTransaction()
        .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
        .replace(containerId, fragment.apply {
            data?.let { arguments = it }
        })

    if (addToBackStack && transaction.isAddToBackStackAllowed) {
        transaction.addToBackStack(fragment::class.java.simpleName)
    }

    transaction.commit()
}

fun AppCompatActivity.replaceFragmentIfNeeded(fragment: Fragment, containerId: Int) {
    val currentFragment = supportFragmentManager.findFragmentById(containerId)
    if (currentFragment?.javaClass != fragment.javaClass) {
        replaceFragment(fragment, containerId, true)
    }
}