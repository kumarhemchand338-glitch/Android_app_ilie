package com.example.di

import android.content.Context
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

    val auth = Firebase.auth
    // Use the project's standard Firestore database. The previous resource value
    // was an applet UUID, not a Firestore database ID, so it selected a non-existent
    // named database and caused profile reads/writes to report the client offline.
    val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()

    val preferences = AppPreferences(appContext)
    val authRepository = AuthRepository(auth)
    val userRepository = UserRepository(firestore, auth)
    val postRepository = PostRepository(firestore, auth)
    val chatRepository = ChatRepository(firestore, auth)
    val opportunityRepository = OpportunityRepository(firestore, auth)
}
