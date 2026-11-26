package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ChispaRepository
import com.example.data.LocalChispaStore
import com.example.data.MicroDramaRepository
import com.example.model.MicroDrama
import com.example.model.MicroDramaCategory
import com.example.model.MicroDramaMetadata
import com.example.model.UiState
import com.example.viewmodel.ChispaViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MicroDramaRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: FirebaseFirestore
    private lateinit var repository: MicroDramaRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        repository = MicroDramaRepository(context)
    }

    @Test
    fun `observeMicroDramas requires authentication and never signs in anonymously`() = runTest {
        val state = repository.observeMicroDramasState().first()
        assertTrue("Expected UiState.Error when unauthenticated", state is UiState.Error)
    }

    @Test
    fun `updateFavoriteStatus rejects blank microdramaId`() = runTest {
        val result = repository.updateFavoriteStatus("   ", isFavorite = true)
        assertTrue(result.isFailure)
    }

    @Test
    fun `saveMicroDramaAsAdmin rejects non-HTTPS videoUrl`() = runTest {
        val insecure = MicroDrama(
            id = "md_insecure",
            title = "Prueba insegura",
            videoUrl = "http://cdn.chispa.tv/video.mp4",
            description = "Descripción de prueba",
            genre = "Drama",
            category = MicroDramaCategory.DRAMA.firestoreValue,
            metadata = MicroDramaMetadata(durationSeconds = 60L)
        )
        val result = repository.saveMicroDramaAsAdmin(insecure, isNew = true)
        assertTrue(result.isFailure)
    }

    @Test
    fun `ChispaViewModel toggleMicroDramaFavorite updates favorite state cleanly`() {
        val vm = ChispaViewModel(
            localStore = LocalChispaStore(context),
            repository = ChispaRepository(db),
            initialUser = null,
            microDramaRepository = repository
        )
        assertFalse(vm.uiState.value.microDramas.any { it.favorite })
        vm.toggleMicroDramaFavorite("md_nonexistent", isFavorite = true)
        assertEquals(emptyList<MicroDrama>(), vm.uiState.value.microDramas)
    }

    @Test
    fun `toggleMicroDramaLike rejects blank id and unauthenticated users without anonymous sign-in`() = runTest {
        val blankResult = repository.toggleMicroDramaLike("   ", liked = true)
        assertTrue(blankResult.isFailure)

        val unauthResult = repository.toggleMicroDramaLike("md_cenizas_01", liked = true)
        assertTrue(unauthResult.isFailure)
        assertTrue(unauthResult.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun `observeMyListMicroDramas requires authentication and never signs in anonymously`() = runTest {
        val state = repository.observeMyListMicroDramasState().first()
        assertTrue("Expected UiState.Error when unauthenticated", state is UiState.Error)
    }

    @Test
    fun `setMicroDramaInMyList and addToMyList reject blank id and unauthenticated users`() = runTest {
        val blankResult = repository.setMicroDramaInMyList("   ", inMyList = true)
        assertTrue(blankResult.isFailure)

        val unauthAdd = repository.addToMyList("md_cenizas_01")
        assertTrue(unauthAdd.isFailure)
        assertTrue(unauthAdd.exceptionOrNull() is IllegalStateException)

        val unauthRemove = repository.removeFromMyList("md_cenizas_01")
        assertTrue(unauthRemove.isFailure)
        assertTrue(unauthRemove.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun `ChispaViewModel toggleMicroDramaBookmark prompts sign-in when unauthenticated`() {
        val vm = ChispaViewModel(
            localStore = LocalChispaStore(context),
            repository = ChispaRepository(db),
            initialUser = null,
            microDramaRepository = repository
        )
        vm.toggleMicroDramaBookmark("md_solo_1")
        assertTrue(vm.uiState.value.myListMicroDramaIds.isEmpty())
        assertTrue(vm.uiState.value.statusSnackbar?.contains("Google") == true)
    }
}
