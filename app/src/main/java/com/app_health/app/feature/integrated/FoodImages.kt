package com.app_health.app.feature.integrated

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RamenDining
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.app_health.app.core.network.SessionRequestTag
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

internal sealed interface FoodImageSource {
    data class Catalog(val id: Long) : FoodImageSource
    data class Personal(val id: Long) : FoodImageSource
    data class Diary(val logId: Long) : FoodImageSource
}

internal fun foodImageSource(food: FoodDto): FoodImageSource? = when {
    !food.has_image || food.id <= 0 -> null
    food.is_custom -> FoodImageSource.Personal(food.id)
    else -> FoodImageSource.Catalog(food.id)
}

internal fun foodImageSource(log: FoodLogDto): FoodImageSource? =
    if (log.id > 0 && ((log.food_id ?: 0) > 0 || (log.custom_food_id ?: 0) > 0))
        FoodImageSource.Diary(log.id) else null

/** Shared by list, diary and home: leave request capacity for normal reads/writes. */
internal class FoodImageLoader(parallelism: Int = 3) {
    private val slots = Semaphore(parallelism)

    suspend fun read(api: AppApi, owner: SessionRequestTag, source: FoodImageSource): ByteArray = slots.withPermit {
        val body = when (source) {
            is FoodImageSource.Catalog -> api.catalogFoodImage(owner, source.id)
            is FoodImageSource.Personal -> api.customFoodImage(owner, source.id)
            is FoodImageSource.Diary -> api.foodLogImage(owner, source.logId)
        }
        body.use { it.bytes() }
    }
}

private val foodImageLoader = FoodImageLoader()

@Composable
fun FoodPhoto(vm: AppViewModel, food: FoodDto, modifier: Modifier = Modifier.size(58.dp)) =
    FoodThumbnail(vm, foodImageSource(food), food.name, modifier, Icons.Default.Restaurant, Mint)

@Composable
fun FoodLogPhoto(vm: AppViewModel, log: FoodLogDto, modifier: Modifier = Modifier.size(48.dp)) =
    FoodThumbnail(vm, foodImageSource(log), log.food_name, modifier, Icons.Default.RamenDining, Color(0xFFE6A24A))

@Composable
private fun FoodThumbnail(vm: AppViewModel, source: FoodImageSource?, label: String,
    modifier: Modifier, fallback: ImageVector, fallbackTint: Color) {
    val imageRevision = vm.state.collectAsState().value.readRevision
    val ctx = try { vm.context() } catch (_: IllegalStateException) { null }
    // A new source/session gets empty state immediately, before its loading effect runs.
    val bitmap = remember(source, ctx, imageRevision) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(source, ctx, imageRevision) {
        if (source == null || ctx == null || !vm.valid(ctx)) return@LaunchedEffect
        try {
            val result = withContext(Dispatchers.IO) {
                val bytes = foodImageLoader.read(vm.api, ctx.owner, source)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 256) sample *= 2
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
                    BitmapFactory.Options().apply { inSampleSize = sample })
            }
            if (vm.valid(ctx)) bitmap.value = result
        } catch (cancelled: CancellationException) { throw cancelled
        } catch (_: Exception) { /* Missing/deleted/unavailable photos retain a neutral icon. */ }
    }
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFFF0F5F2)), contentAlignment = Alignment.Center) {
        val current = bitmap.value
        if (current != null) Image(current.asImageBitmap(), label, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(fallback, null, tint = fallbackTint, modifier = Modifier.size(24.dp))
    }
}
