package ar.com.listadomestica.live

import android.content.pm.ApplicationInfo
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/** Esta versión se compiló con un proyecto Firebase, así que ofrece listas en vivo. */
fun createLiveLists(): LiveLists? {
    val debuggable = FirebaseApp.getInstance().applicationContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE
    if (debuggable == 0) {
        // Demuestra ante Firebase que quien llama es esta app, con su firma, en un teléfono real.
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
    }
    return FirebaseLiveLists(FirebaseFirestore.getInstance(), FirebaseAuth.getInstance())
}
