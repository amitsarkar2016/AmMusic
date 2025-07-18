package com.codetaker.ammusic.di

import android.app.Application
import com.codetaker.ammusic.data.local.db.AppDatabase
import com.codetaker.ammusic.data.local.db.PlaylistDao
import com.codetaker.ammusic.data.local.db.SongDao
import com.codetaker.ammusic.data.repositories.SongsRepository
import com.codetaker.ammusic.utils.PreferencesManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideAppDatabase(application: Application): AppDatabase {
        return AppDatabase.getDatabase(application)
    }

    @Provides
    @Singleton
    fun provideSongDao(appDatabase: AppDatabase): SongDao {
        return appDatabase.songDao()
    }

    @Provides
    @Singleton
    fun providePlaylistDao(appDatabase: AppDatabase): PlaylistDao {
        return appDatabase.playlistDao()
    }

    @Provides
    @Singleton
    fun provideSongsRepository(
        application: Application,
        appDatabase: AppDatabase,
        preferencesManager: PreferencesManager,
    ): SongsRepository {
        return SongsRepository(application, appDatabase, preferencesManager)
    }
}
