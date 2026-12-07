package info.upump.database.repo

import android.util.Log
import androidx.room.Transaction
import info.upump.database.RepoActionsSpecific
import info.upump.database.RoomDB
import info.upump.database.entities.ExerciseEntity
import info.upump.database.entities.ExerciseFullEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExerciseRepo @Inject constructor(db: RoomDB, private val setsRepo: SetsRepo) :
    RepoActionsSpecific<ExerciseEntity, ExerciseFullEntity> {
    private val exerciseDao = db.exerciseDao()


    override fun getAllFullEntityByParent(parentId: Long): Flow<List<ExerciseFullEntity>> {
        return exerciseDao.getAllByParent(parentId)
    }

    @Transaction
    override fun delete(id: Long) {
        exerciseDao.deleteBy(id)
    }

    @Transaction
    override fun deleteByParent(parentId: Long) {
        val listParentIdForNext = exerciseDao.getListIdForNextByParent(parentId)
        exerciseDao.deleteByParent(parentId)
        listParentIdForNext.forEach {
            setsRepo.deleteByParent(it)
        }
    }

    override fun deleteChilds(parentId: Long) {
        TODO("Not yet implemented")
    }


    override fun update(item: ExerciseEntity): ExerciseEntity {
        exerciseDao.updateAll(listOf(item))
        return item
    }

    fun getMaxOrderIndexByParent(parentId: Long): Int =
        exerciseDao.getMaxOrderIndexByParent(parentId) ?: -1

    fun updateAll(list: List<ExerciseEntity>) {
        exerciseDao.updateAll(list)
    }

    override fun save(item: ExerciseEntity): ExerciseEntity {
        // kimi по запросу закоментить Log.d("Save exercise", "save ExerciseEntity")
        val id = exerciseDao.save(item)
        item._id = id

        return item
    }

    override fun getFullEntityBy(id: Long): Flow<ExerciseFullEntity> {
        return exerciseDao.getFullEntityBy(id)
    }


    override fun getAllFullEntity(): Flow<List<ExerciseFullEntity>> {
        return exerciseDao.getAllFullEntities()
    }

    override fun getAllFullEntityTemplate(): Flow<List<ExerciseFullEntity>> {
        return exerciseDao.getAllFullTemplateEntity()

    }

    override fun getAllFullEntityPersonal(): Flow<List<ExerciseFullEntity>> {
        TODO("Not yet implemented")
    }

    override fun getAllFullEntityDefault(): Flow<List<ExerciseFullEntity>> {
        TODO("Not yet implemented")
    }
}
