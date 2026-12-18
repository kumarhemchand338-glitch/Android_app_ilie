package com.example.di

import android.content.Context
import com.example.R
import com.example.data.local.AppPreferences
import com.example.data.repository.AuthRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.OpportunityRepository
import com.example.data.repository.PostRepository
import com.example.data.repository.UserRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val databaseId: String = appContext.getString(R.string.firestore_database_id)

    val auth = Firebase.auth
    // This AI Studio project provisions a named Firestore database (also declared
    // in firebase.json). Do not silently switch to "(default)": that points at a
    // different database and leaves profile reads/writes disconnected from the app data.
    val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)

    val preferences = AppPreferences(appContext)
    val authRepository = AuthRepository(auth)
    val userRepository = UserRepository(firestore, auth)
    val postRepository = PostRepository(firestore, auth)
    val chatRepository = ChatRepository(firestore, auth)
    val opportunityRepository = OpportunityRepository(firestore, auth)
}
