package com.inkplan.handwriting.ocr

import com.inkplan.handwriting.data.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class HandwrittenPlanParserTest {

    private val refDate: LocalDate = LocalDate.of(2026, 11, 22)

    @Test
    fun parsesNumberedAndBulletedMixedPlan() {
        val boxes = listOf(
            OcrBox("11月22日 今日计划", 100f, 40f, 460f, 80f),
            OcrBox("1. 09:00-10:30 产品需求评审会 ★", 100f, 120f, 620f, 160f),
            OcrBox("2. 11:00 整理接口文档", 100f, 200f, 480f, 240f),
            OcrBox("3. 下午2点半 牙医复诊", 100f, 280f, 460f, 320f),
            OcrBox("□ 买牛奶和全麦面包", 100f, 360f, 450f, 400f),
            OcrBox("□ 晚上8点 跑步 5 公里", 100f, 440f, 470f, 480f)
        )

        val result = HandwrittenPlanParser.parse(boxes, refDate)

        assertEquals("2026-11-22", result.detectedDate)
        assertEquals(5, result.items.size)

        assertEquals("产品需求评审会", result.items[0].title)
        assertEquals("09:00", result.items[0].startTime)
        assertEquals("10:30", result.items[0].endTime)
        assertEquals(TaskPriority.HIGH, result.items[0].priority)
        assertEquals("工作", result.items[0].category)

        assertEquals("整理接口文档", result.items[1].title)
        assertEquals("11:00", result.items[1].startTime)
        assertNull(result.items[1].endTime)

        assertEquals("牙医复诊", result.items[2].title)
        assertEquals("14:30", result.items[2].startTime)
        assertEquals("健康", result.items[2].category)

        assertEquals("买牛奶和全麦面包", result.items[3].title)
        assertNull(result.items[3].startTime)
        assertEquals("生活", result.items[3].category)

        assertEquals("跑步 5 公里", result.items[4].title)
        assertEquals("20:00", result.items[4].startTime)
        assertEquals("健康", result.items[4].category)
    }

    @Test
    fun keepsPlainLineByLineItemsSeparateWhenNotIndented() {
        val boxes = listOf(
            OcrBox("9点 早餐+查看邮件", 100f, 100f, 400f, 136f),
            OcrBox("10:30 客户电话沟通", 100f, 155f, 420f, 191f),
            OcrBox("买猫粮", 100f, 210f, 240f, 246f),
            OcrBox("整理桌面", 102f, 265f, 260f, 301f)
        )

        val result = HandwrittenPlanParser.parse(boxes, refDate)

        assertEquals(4, result.items.size)
        assertEquals("09:00", result.items[0].startTime)
        assertEquals("早餐+查看邮件", result.items[0].title)
        assertEquals("10:30", result.items[1].startTime)
        assertEquals("客户电话沟通", result.items[1].title)
        assertEquals("买猫粮", result.items[2].title)
        assertEquals("整理桌面", result.items[3].title)
    }

    @Test
    fun mergesClearlyIndentedContinuationAfterNumberedItem() {
        val boxes = listOf(
            OcrBox("1. 准备下周汇报 PPT", 100f, 100f, 480f, 136f),
            OcrBox("需要把Q3数据图表补齐", 150f, 150f, 520f, 186f),
            OcrBox("2. 拿快递", 100f, 210f, 300f, 246f)
        )

        val result = HandwrittenPlanParser.parse(boxes, refDate)

        assertEquals(2, result.items.size)
        assertEquals("准备下周汇报 PPT 需要把Q3数据图表补齐", result.items[0].title)
        assertEquals("拿快递", result.items[1].title)
    }

    @Test
    fun joinsSplitOcrBoxesOnSameRowWithCorrectSpacing() {
        val boxes = listOf(
            OcrBox("9点-10点半", 80f, 100f, 220f, 136f),
            OcrBox("背英语单词", 250f, 103f, 460f, 138f),
            OcrBox("50个", 468f, 102f, 540f, 137f)
        )

        val result = HandwrittenPlanParser.parse(boxes, refDate)

        assertEquals(1, result.items.size)
        assertEquals("09:00", result.items[0].startTime)
        assertEquals("10:30", result.items[0].endTime)
        assertEquals("背英语单词50个", result.items[0].title)
        assertEquals("学习", result.items[0].category)
    }

    @Test
    fun doesNotDropFirstRowIfDateAppearsWithActualTask() {
        val boxes = listOf(
            OcrBox("11月22日 买生日蛋糕", 100f, 40f, 450f, 76f),
            OcrBox("下午4点 取快递", 100f, 100f, 400f, 136f)
        )

        val result = HandwrittenPlanParser.parse(boxes, refDate)

        assertEquals("2026-11-22", result.detectedDate)
        assertEquals(2, result.items.size)
        assertEquals("11月22日 买生日蛋糕", result.items[0].title)
        assertEquals("16:00", result.items[1].startTime)
        assertEquals("取快递", result.items[1].title)
    }

    @Test
    fun parsesEnglishDailyPlan() {
        val boxes = listOf(
            OcrBox("Dec 6 Daily Plan", 100f, 40f, 460f, 80f),
            OcrBox("1. 9:00 AM - 10:30 AM Team meeting ★", 100f, 120f, 640f, 160f),
            OcrBox("2. 2pm Dentist appointment", 100f, 200f, 500f, 240f),
            OcrBox("□ Buy milk and eggs", 100f, 280f, 460f, 320f),
            OcrBox("- 8pm Running 5km", 100f, 360f, 420f, 400f)
        )

        val result = HandwrittenPlanParser.parse(boxes, refDate)

        assertEquals("2026-12-06", result.detectedDate)
        assertEquals(4, result.items.size)

        assertEquals("Team meeting", result.items[0].title)
        assertEquals("09:00", result.items[0].startTime)
        assertEquals("10:30", result.items[0].endTime)
        assertEquals(TaskPriority.HIGH, result.items[0].priority)
        assertEquals("工作", result.items[0].category)

        assertEquals("Dentist appointment", result.items[1].title)
        assertEquals("14:00", result.items[1].startTime)
        assertEquals("健康", result.items[1].category)

        assertEquals("Buy milk and eggs", result.items[2].title)
        assertNull(result.items[2].startTime)
        assertEquals("生活", result.items[2].category)

        assertEquals("Running 5km", result.items[3].title)
        assertEquals("20:00", result.items[3].startTime)
        assertEquals("健康", result.items[3].category)
    }

    @Test
    fun parsesTraditionalChinesePlan() {
        val boxes = listOf(
            OcrBox("11月22日 今日計畫", 100f, 40f, 460f, 80f),
            OcrBox("1. 下午2點半 牙醫複診", 100f, 120f, 480f, 160f),
            OcrBox("□ 買牛奶與麵包", 100f, 200f, 420f, 240f)
        )

        val result = HandwrittenPlanParser.parse(boxes, refDate)

        assertEquals("2026-11-22", result.detectedDate)
        assertEquals(2, result.items.size)
        assertEquals("牙醫複診", result.items[0].title)
        assertEquals("14:30", result.items[0].startTime)
        assertEquals("健康", result.items[0].category)
        assertEquals("買牛奶與麵包", result.items[1].title)
        assertEquals("生活", result.items[1].category)
    }

    @Test
    fun parsesJapaneseDailyPlan() {
        val boxes = listOf(
            OcrBox("12月6日 今日の予定", 100f, 40f, 460f, 80f),
            OcrBox("1. 午前9時〜10時半 チーム会議 ★", 100f, 120f, 620f, 160f),
            OcrBox("2. 午後2時半 歯医者", 100f, 200f, 460f, 240f),
            OcrBox("□ 牛乳を買う", 100f, 280f, 380f, 320f),
            OcrBox("□ 夜8時 ランニング", 100f, 360f, 420f, 400f)
        )

        val result = HandwrittenPlanParser.parse(boxes, refDate)

        assertEquals("2026-12-06", result.detectedDate)
        assertEquals(4, result.items.size)

        assertEquals("チーム会議", result.items[0].title)
        assertEquals("09:00", result.items[0].startTime)
        assertEquals("10:30", result.items[0].endTime)
        assertEquals(TaskPriority.HIGH, result.items[0].priority)
        assertEquals("工作", result.items[0].category)

        assertEquals("歯医者", result.items[1].title)
        assertEquals("14:30", result.items[1].startTime)
        assertEquals("健康", result.items[1].category)

        assertEquals("牛乳を買う", result.items[2].title)
        assertEquals("生活", result.items[2].category)

        assertEquals("ランニング", result.items[3].title)
        assertEquals("20:00", result.items[3].startTime)
        assertEquals("健康", result.items[3].category)
    }
}
