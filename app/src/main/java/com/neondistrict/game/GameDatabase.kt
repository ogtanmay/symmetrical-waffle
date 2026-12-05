package com.neondistrict.game

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "player_profile")
data class PlayerProfile(
    @PrimaryKey val id: Int = 1,
    val cash: Int = 2500,
    val unlockedChapter: Int = 1,
    val stars: Int = 0,
    val ownedWeapons: String = "Pistol",
    val ownedVehicles: String = "Coupe",
    val graphicsQuality: String = "Medium",
    val highScore: Int = 0
)

@Dao
interface PlayerProfileDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observe(): Flow<PlayerProfile?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertInitial(profile: PlayerProfile)

    @Query("UPDATE player_profile SET cash = cash + :amount WHERE id = 1")
    suspend fun addCash(amount: Int)

    @Query("UPDATE player_profile SET graphicsQuality = :quality WHERE id = 1")
    suspend fun setGraphicsQuality(quality: String)

    @Query(
        "UPDATE player_profile SET " +
            "highScore = CASE WHEN :score > highScore THEN :score ELSE highScore END, " +
            "cash = cash + :reward, " +
            "unlockedChapter = CASE WHEN unlockedChapter < :nextChapter THEN :nextChapter ELSE unlockedChapter END, " +
            "stars = CASE WHEN :earnedStars > stars THEN :earnedStars ELSE stars END " +
            "WHERE id = 1"
    )
    suspend fun completeChapter(score: Int, reward: Int, nextChapter: Int, earnedStars: Int)

    @Query(
        "UPDATE player_profile SET " +
            "highScore = CASE WHEN :score > highScore THEN :score ELSE highScore END, " +
            "cash = cash + :reward WHERE id = 1"
    )
    suspend fun bankRun(score: Int, reward: Int)

    @Query(
        "UPDATE player_profile SET cash = cash - :cost, " +
            "ownedVehicles = ownedVehicles || ',' || :vehicle " +
            "WHERE id = 1 AND cash >= :cost AND instr(',' || ownedVehicles || ',', ',' || :vehicle || ',') = 0"
    )
    suspend fun buyVehicle(vehicle: String, cost: Int)

    @Query(
        "UPDATE player_profile SET cash = cash - :cost, " +
            "ownedWeapons = ownedWeapons || ',' || :weapon " +
            "WHERE id = 1 AND cash >= :cost AND instr(',' || ownedWeapons || ',', ',' || :weapon || ',') = 0"
    )
    suspend fun buyWeapon(weapon: String, cost: Int)
}

@Database(entities = [PlayerProfile::class], version = 1, exportSchema = false)
abstract class GameDatabase : RoomDatabase() {
    abstract fun playerProfileDao(): PlayerProfileDao

    companion object {
        @Volatile
        private var instance: GameDatabase? = null

        fun get(context: Context): GameDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GameDatabase::class.java,
                    "neon-district.db"
                ).build().also { instance = it }
            }
    }
}
