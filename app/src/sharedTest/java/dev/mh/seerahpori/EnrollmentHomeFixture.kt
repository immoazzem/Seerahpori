package dev.mh.seerahpori

import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/** Invented text only. No HTTP, cookies, account identity or lesson reads. */
internal object EnrollmentHomeFixture {
    const val oldTitle="Fixture first course"
    const val newTitle="Fixture second course"
    const val heading="<header class='my-courses__head'><h1>আমার কোর্স</h1></header>"
    const val otherHeading="<header class='my-courses__head'><h1>আমার বই</h1></header>"
    const val zero="<section class='my-courses__empty'><p>কোনো কোর্স নেই।</p></section>"
    fun doc(content:String,url:String=Student.MINE):Document =
        Jsoup.parse("<main class='dash'>"+content+"</main>",url)
    fun card(name:String,slug:String) =
        "<article class='my-course'><h3 class='my-course__title'>"+name+"</h3>"+
        "<a class='my-course__cta' href='/learn/"+slug+"/sample'>Continue</a></article>"

    fun read(page:(String)->Document):Library=Student.library(page)
}
