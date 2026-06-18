package com.example.fliptimer.di

import android.content.Context
import androidx.room.Room
import com.example.fliptimer.data.db.AppDatabase
import com.example.fliptimer.data.repository.TimerRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "flip_timer.db"
        ).build()
    }

    @Provides
    @Singleton
    fun provideTimerRepository(db: AppDatabase): TimerRepository {
        return TimerRepository(db)
    }
}
