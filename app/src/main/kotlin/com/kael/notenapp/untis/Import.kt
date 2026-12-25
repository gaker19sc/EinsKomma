package com.kael.notenapp.untis

import com.kael.notenapp.model.Subject
import java.util.UUID

object Import {
    fun subjectsFromTimetable(master: UntisMaster, periods: List<UntisPeriod>): List<Subject> {
        val subjectCounts = HashMap<Int, Int>()
        val teacherCounts = HashMap<Int, HashMap<Int, Int>>() // subjectId -> (teacherId -> count)

        for (period in periods) {
            val elements = period.elements ?: continue
            val teachersInPeriod = HashMap<Int, Int>()
            for (el in elements) {
                if (el.type == "TEACHER") {
                    val tid = el.orgId ?: el.id ?: continue
                    if (tid != 0) teachersInPeriod.merge(tid, 1, Int::plus)
                }
            }
            for (el in elements) {
                if (el.type != "SUBJECT") continue
                val sid = el.orgId ?: el.id ?: continue
                if (sid == 0) continue
                subjectCounts.merge(sid, 1, Int::plus)
                for ((tid, count) in teachersInPeriod) {
                    teacherCounts.getOrPut(sid) { HashMap() }.merge(tid, count, Int::plus)
                }
            }
        }

        val subjectById = master.subjects?.associateBy { it.id } ?: emptyMap()
        val teacherById = master.teachers?.associateBy { it.id } ?: emptyMap()

        return subjectCounts.entries
            .sortedByDescending { it.value }
            .mapNotNull { (sid, count) ->
                val s = subjectById[sid] ?: return@mapNotNull null
                val teacherId = teacherCounts[sid]?.maxByOrNull { it.value }?.key
                val teacher = teacherId?.let { teacherById[it] }
                Subject(
                    id = UUID.randomUUID().toString(),
                    untisSubjectId = sid,
                    name = s.longName ?: s.name ?: "#$sid",
                    teacherName = teacher?.longName ?: teacher?.name ?: teacherId?.let { "#$it" },
                )
            }
            .distinctBy { it.untisSubjectId }
    }
}