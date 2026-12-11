package com.tongwen.app.data

/** 发文单位静态表：43 个部门 = 16 个学院 + 27 个校级职能部门。 */
object Depts {

    val colleges = listOf(
        "中德智能制造学院",
        "人工智能学院",
        "城市交通与物流学院",
        "新材料与新能源学院",
        "健康与环境工程学院",
        "创意设计学院",
        "创新创业学院",
        "外国语学院",
        "工程物理学院",
        "未来技术学院",
        "集成电路与光电芯片学院",
        "药学院",
        "音乐学院",
        "体育与艺术学院",
        "商学院",
        "继续教育学院",
    )

    val functional = listOf(
        "党政办公室",
        "党委组织部（党委统战部）",
        "党委宣传部",
        "纪检监察室",
        "人力资源部",
        "教务部",
        "研究生院",
        "科研与校企合作部",
        "学生部",
        "校团委",
        "学生就业指导中心",
        "国际合作与交流部（港澳台工作办公室）",
        "计划财务部",
        "国有资产与实验室管理开发部",
        "后勤部",
        "安全保卫中心",
        "图书馆",
        "信息中心",
        "网络安全和信息化工作办公室",
        "教学质量督导室",
        "发展规划部",
        "工会",
        "采购与招投标管理中心",
        "算力中心委员会（办公室）",
        "校医院",
        "餐饮服务中心",
        "体育场馆管理中心",
    )

    val identities = listOf("本科生", "研究生", "教职工")

    /** 判断一个发文单位是不是学院（含未收录的新学院，按后缀兜底）。 */
    fun isCollege(dept: String): Boolean =
        dept in colleges || (dept.endsWith("学院") && dept !in functional)

    /**
     * 部门级受众先验。返回 null 表示"不分人群"。
     * 这是硬过滤，用来在列表层就把明显无关的公文挡掉，不消耗 AI。
     */
    fun audiencePrior(dept: String): Set<String>? = when (dept) {
        "人力资源部", "工会", "党委组织部（党委统战部）",
        "教学质量督导室", "纪检监察室", "发展规划部" -> setOf("教师", "行政人员")
        "研究生院" -> setOf("研究生", "教师")
        "学生部", "校团委", "学生就业指导中心" -> setOf("本科生", "研究生")
        else -> null
    }

    /** 该部门的公文对当前身份是否可能相关。 */
    fun visibleTo(dept: String, identity: String): Boolean {
        val prior = audiencePrior(dept) ?: return true
        return when (identity) {
            "本科生" -> prior.contains("本科生")
            "研究生" -> prior.contains("研究生")
            else -> prior.contains("教师") || prior.contains("行政人员")
        }
    }
}
