package com.wordpalace.app.core.content

data class ReciteSentence(val en: String, val zh: String, val tag: String)

/** 随机朗诵 · 句子朗诵的内置句库（2.8，24 句日常/学习/成长主题的实用英文句子） */
object ReciteSentences {
    val all: List<ReciteSentence> = listOf(
        ReciteSentence("The earlier you start, the more you will learn.", "越早开始，学到的就越多。", "学习"),
        ReciteSentence("Practice makes perfect, but only if you practice the right way.", "熟能生巧，但前提是用对方法练习。", "学习"),
        ReciteSentence("Small steps every day add up to big progress.", "每天迈出一小步，日积月累就是大进步。", "成长"),
        ReciteSentence("Don't be afraid of making mistakes; they are part of learning.", "别怕犯错，错误是学习的一部分。", "学习"),
        ReciteSentence("Could you tell me how to get to the nearest subway station?", "请问去最近的地铁站怎么走？", "旅行"),
        ReciteSentence("I would like a cup of coffee and a sandwich, please.", "请给我一杯咖啡和一个三明治。", "点餐"),
        ReciteSentence("What time does the library open on weekends?", "图书馆周末几点开门？", "校园"),
        ReciteSentence("I'm looking for a quiet place to study for my exam.", "我在找一个能安静复习考试的地方。", "校园"),
        ReciteSentence("Thank you for your help; I really appreciate it.", "谢谢你的帮助，我真的很感激。", "日常"),
        ReciteSentence("Could you say that again more slowly, please?", "你能再说一遍，说慢一点吗？", "日常"),
        ReciteSentence("Reading for pleasure is one of the best ways to improve your English.", "为了兴趣而阅读是提高英语的最好方法之一。", "阅读"),
        ReciteSentence("The book is worth reading because it changes the way you think.", "这本书值得一读，因为它会改变你看问题的方式。", "阅读"),
        ReciteSentence("Health is more important than anything else.", "健康比任何东西都重要。", "生活"),
        ReciteSentence("Getting enough sleep helps you focus better the next day.", "睡够了，第二天才能更专注。", "生活"),
        ReciteSentence("A journey of a thousand miles begins with a single step.", "千里之行，始于足下。", "成长"),
        ReciteSentence("Time flies when you are doing something you enjoy.", "做自己喜欢的事时，时间过得特别快。", "日常"),
        ReciteSentence("I usually spend half an hour reviewing words before bed.", "我通常睡前花半小时复习单词。", "学习"),
        ReciteSentence("If I had more time, I would learn another language.", "如果我有更多时间，我会再学一门语言。", "成长"),
        ReciteSentence("Technology has made it easier for us to get information.", "科技让我们获取信息变得更容易。", "科技"),
        ReciteSentence("We should protect the environment for future generations.", "我们应该为后代保护环境。", "生活"),
        ReciteSentence("Never give up; tomorrow may be better than today.", "永远不要放弃，明天可能比今天更好。", "成长"),
        ReciteSentence("Keep your curiosity alive, and learning will never feel like a chore.", "保持好奇心，学习就永远不会像苦差事。", "成长"),
        ReciteSentence("Can I have the bill, please? We are in a hurry.", "请结账好吗？我们赶时间。", "点餐"),
        ReciteSentence("The train is delayed by twenty minutes because of the heavy rain.", "因为大雨，火车晚点了二十分钟。", "旅行"),
    )
}
