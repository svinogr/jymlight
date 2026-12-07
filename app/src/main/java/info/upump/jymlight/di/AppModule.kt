package info.upump.jymlight.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import info.upump.database.RoomDB
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideRoomDB(@ApplicationContext context: Context): RoomDB =
        Room.databaseBuilder(context, RoomDB::class.java, RoomDB.BASE_NAME)
            .createFromAsset(RoomDB.BASE_NAME)
            .addMigrations(RoomDB.MIGRATION_1to2, RoomDB.MIGRATION_2to3, RoomDB.MIGRATION_3to4)
            .build()

    // скоуп с временем жизни приложения: запись в БД переживает уничтожение экрана/ViewModel
    @Provides
    @Singleton
    fun provideAppScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
