package com.aether.browser15x

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(20,24,20,20) }
  root.addView(TextView(this).apply { text="AETHER 15X Browser"; textSize=25f; gravity=Gravity.CENTER; setPadding(0,8,0,18) })
  root.addView(TextView(this).apply { text="Choose how many independent browser tabs to launch (1–15)." })
  val count=Spinner(this)
  count.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,(1..15).map{"$it tabs"})
  root.addView(count)
  root.addView(Button(this).apply { text="OPEN TABS"; setOnClickListener {
   val n=count.selectedItemPosition+1
   for(i in 1..n) {
    val c=Class.forName("com.aether.browser15x.TabActivity$i")
    startActivity(Intent(this@MainActivity,c).putExtra("tab_no",i))
   }
  } })
  root.addView(TextView(this).apply { text="Safety: free public proxies may be monitored, unstable, or unsafe. Do not use them for banking, passwords, or private accounts."; setPadding(0,18,0,0); textSize=13f })
  setContentView(root)
 }
}
