package ar.com.listadomestica.live

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/** Esta versión se compiló con un proyecto Firebase, así que ofrece listas en vivo. */
fun createLiveLists(): LiveLists? = FirebaseLiveLists(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance())
