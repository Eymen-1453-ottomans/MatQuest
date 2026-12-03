/*
 * Repository.kt — MatQuest
 *
 * Motorun kalıcı kayıt arayüzü. Motor (GameEngine) Android'e bağımlı değildir; kayıtları bu
 * arayüz üzerinden "ateşle-unut" biçiminde gönderir. RoomRepository yazmaları tek bir arka plan
 * kuyruğunda sırayla yapar, böylece arayüz hiç beklemez ve yazma sırası korunur.
 */
package com.matquest.app.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Uygulama açılırken veritabanından okunan her şey. */
data class Snapshot(
    val profile: PlayerProfile?,
    val progress: List<ContinentProgress>,
    val concepts: List<LearnedConcept>,
    val examples: List<SolvedExample>,
    val certificates: List<EarnedCertificate>,
    val quests: List<ClaimedQuest>,
)

interface Persistence {
    fun saveProfile(p: PlayerProfile)
    fun saveProgress(p: List<ContinentProgress>)
    fun saveConcept(c: LearnedConcept)
    fun saveExample(e: SolvedExample)
    fun saveCertificate(c: EarnedCertificate)
    fun saveQuest(q: ClaimedQuest)
    fun clearAll()
}

/** Testler ve önizlemeler için: hiçbir şey kaydetmez. */
object NoPersistence : Persistence {
    override fun saveProfile(p: PlayerProfile) {}
    override fun saveProgress(p: List<ContinentProgress>) {}
    override fun saveConcept(c: LearnedConcept) {}
    override fun saveExample(e: SolvedExample) {}
    override fun saveCertificate(c: EarnedCertificate) {}
    override fun saveQuest(q: ClaimedQuest) {}
    override fun clearAll() {}
}

@OptIn(ExperimentalCoroutinesApi::class)
class RoomRepository(private val db: MatQuestDatabase) : Persistence {
    private val dao = db.dao()
    // Tek iş parçacıklı yazma kuyruğu → yazmalar gönderildiği sırayla uygulanır.
    private val writer = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + writer)

    suspend fun load(): Snapshot = withContext(writer) {
        Snapshot(dao.profile(), dao.progress(), dao.concepts(), dao.examples(), dao.certificates(), dao.quests())
    }

    // Not: Çağıran taraf her zaman copy() ile anlık görüntü gönderir.
    override fun saveProfile(p: PlayerProfile) { scope.launch { dao.putProfile(p) } }
    override fun saveProgress(p: List<ContinentProgress>) { scope.launch { dao.putProgress(p) } }
    override fun saveConcept(c: LearnedConcept) { scope.launch { dao.putConcept(c) } }
    override fun saveExample(e: SolvedExample) { scope.launch { dao.putExample(e) } }
    override fun saveCertificate(c: EarnedCertificate) { scope.launch { dao.putCertificate(c) } }
    override fun saveQuest(q: ClaimedQuest) { scope.launch { dao.putQuest(q) } }
    override fun clearAll() {
        scope.launch {
            dao.clearProfile(); dao.clearProgress(); dao.clearConcepts()
            dao.clearExamples(); dao.clearCertificates(); dao.clearQuests()
        }
    }
}
