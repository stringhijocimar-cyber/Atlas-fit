package br.com.atlasfit

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class UniqueHealthImportTest {
    private fun w(text: String,x: Int,y: Int) = UniqueHealthImport.Word(text,x.toDouble(),y.toDouble())
    private fun anchors() = listOf(
        w("Unique Health",240,150), w("Relatório de análise de composição humana",1700,150),
        w("Composição do corpo humano",360,540), w("Síntese do corpo",300,930)
    )
    @Test fun measuredValuesNotReferenceRangesAndPartialHistory() {
        val words = anchors() + listOf(
            w("15/11/2025",460,384),w("08:12:33",680,384),w("Peso",1040,674),w("76.4kg",1045,705),
            w("Massa gorda(kg)",240,683),w("13.2",435,683),w("Padrão(7~19)",640,683),
            w("IMC",120,1014),w("18.5",560,1005),w("25",802,1005),w("24.1",1125,1014),
            w("Massa muscular",180,1583),w("45",550,1583),w("65",810,1583),w("58.4",1127,1583),
            w("Relação de gordura(%)",175,2007),w("12",570,2007),w("22",790,2007),w("17.3",1135,2007),
            w("Braço esquerdo",1290,1740),w("Massa gorda do braço esquerdo1.3kg",1440,1760),w("Proporção padrão de gordura145.5%",1430,1780),
            w("Peso(kg)",1260,2795),w("Índice qualidade muscular esquelética(kg)",1300,2894),w("Relação de gordura(%)",1280,2998),
            w("77.1",1466,2757),w("0.00",1466,2880),w("0.00",1466,2985),w("11.14.25",1461,3094),w("06:28",1461,3119),
            w("76.4",2250,2775),w("36.2",2250,2860),w("17.3",2250,2968),w("11.15.25",2250,3094),w("08:12",2250,3119)
        )
        val result = UniqueHealthImport.parse(words,LocalDate.of(2025,11,20))
        assertEquals(2,result.rows.size)
        val previous = result.rows.first()
        assertEquals("2025-11-14",previous.getString("date"))
        assertEquals(77.1,previous.getDouble("weight"),0.001)
        assertFalse(previous.has("fat"))
        assertFalse(previous.has("skeletalKg"))
        val current = result.rows.last()
        assertEquals(76.4,current.getDouble("weight"),0.001)
        assertEquals(13.2,current.getDouble("fatKg"),0.001)
        assertEquals(24.1,current.getDouble("bmi"),0.001)
        assertEquals(58.4,current.getDouble("muscle"),0.001)
        assertEquals("kg",current.getString("muscleUnit"))
        assertEquals(17.3,current.getDouble("fat"),0.001)
        assertEquals(36.2,current.getDouble("skeletalKg"),0.001)
        assertEquals(1.3,current.getDouble("armLeftFatKg"),0.001)
        assertEquals(145.5,current.getDouble("armLeftFatRefPct"),0.001)
        assertFalse(current.has("heartRate"))
    }

    @Test fun shiftedOrUnrecognizedLayoutIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            UniqueHealthImport.parse(listOf(w("Peso",1040,674),w("72",1045,705)))
        }
    }

    @Test fun doesNotInferMissingMeasurementFromReference() {
        val words = anchors() + listOf(w("Massa muscular",180,1583),w("45",550,1583),w("65",810,1583),
            w("Massa gorda",240,683),w("11.4",435,683))
        val result = UniqueHealthImport.parse(words,LocalDate.of(2025,11,20))
        assertEquals("",result.rows.single().getString("date"))
        assertFalse(result.rows.single().has("muscle"))
        assertEquals(11.4,result.rows.single().getDouble("fatKg"),0.001)
    }
    @Test fun coachUsesOnlyPresentVendorMetricsAndRecognizesSameDevice() {
        val old = org.json.JSONObject().put("date","2025-11-14").put("source","Unique Health · 06:28").put("weight",77.1)
        val current = org.json.JSONObject().put("date","2025-11-15").put("source","Unique Health · 08:12").put("weight",76.4)
            .put("fat",17.3).put("waterKg",45.0).put("heightCm",175.0).put("ageYears",42.0)
        val bio=CoachBio.from(listOf(old,current),LocalDate.of(2025,11,20))
        assertEquals("2025-11-14",bio.comparedDate)
        assertEquals(-0.7,bio.deltaWeight!!,0.0001)
        assertNull(bio.deltaFat)
        assertNull(bio.lean)
        assertEquals(45.0,bio.waterKg!!,0.0001)
        assertEquals(42.0,bio.ageYears!!,0.0001)
    }
}
