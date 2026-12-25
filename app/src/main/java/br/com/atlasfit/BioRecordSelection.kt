package br.com.atlasfit

import org.json.JSONObject
import java.time.LocalDate

/** UI batch state indexes the original rows, including two measurements on the same date. */
internal class BioRecordSelection(entries:List<JSONObject>) {
    val rows=entries.map{JSONObject(it.toString())}.toMutableList()
    private val chosen=mutableSetOf<Int>()
    val count get()=chosen.size
    fun checked(index:Int)=index in chosen
    fun select(index:Int,selected:Boolean) {
        require(index in rows.indices)
        if(selected)chosen.add(index) else chosen.remove(index)
    }
    fun selectAll(){chosen.addAll(rows.indices)}
    fun clear(){chosen.clear()}
    fun update(index:Int,row:JSONObject){rows[index]=JSONObject(row.toString())}
    fun selectedRows()=rows.filterIndexed{index,_->index in chosen}
}

internal object BioRecordTools {
    private val positiveOnly=setOf("weight","fat","fatKg","leanKg","muscle","musclePct","skeletalKg","skeletalPct","water","waterKg","heightCm")
    fun placeholder(key:String,value:Double)=key in positiveOnly&&value==0.0
    fun value(row:JSONObject,key:String)=row.number(key)?.takeUnless{placeholder(key,it)}
    fun withoutPlaceholders(row:JSONObject):JSONObject=JSONObject(row.toString()).apply {
        positiveOnly.forEach{key->if(number(key)==0.0){remove(key);remove(key+"Unit")}}
    }
    private val timedSource=Regex("^(.*?) · ((?:[01][0-9]|2[0-3]):[0-5][0-9](?::[0-5][0-9])?)$")
    fun time(row:JSONObject)=timedSource.matchEntire(row.optString("source").trim())?.groupValues?.get(2)
    fun source(row:JSONObject)=timedSource.matchEntire(row.optString("source").trim())?.groupValues?.get(1)
        ?:row.optString("source").trim().ifBlank{"Avaliação corporal"}
    fun newestFirst(rows:List<JSONObject>)=rows.sortedWith(compareByDescending<JSONObject>{it.optString("date").localDate()?:LocalDate.MIN}.thenByDescending{time(it).orEmpty()})
}
