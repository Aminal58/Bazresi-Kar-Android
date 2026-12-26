package ir.gov.mcls.bazresikar

import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

class MainActivity : Activity() {
    private val importReq=4101; private val backupReq=4102; private val csvReq=4103
    private var db:SQLiteDatabase?=null; private var table:String?=null; private var query=""; private var linkColumn:String?=null; private var linkValue:String?=null; private var offset=0; private var parentTable:String?=null
    private lateinit var dbFile:File; private lateinit var root:LinearLayout
    private data class Record(val id:Long,val fields:LinkedHashMap<String,String>)
    private val names=mapOf("Baz_Tbl_kargah" to "کارگاه‌ها","Baz_Tbl_ghireHadese" to "بازرسی‌های غیرحادثه‌ای","Baz_Tbl_hadese" to "حوادث","Baz_Tbl_hadese_dide" to "حادثه‌دیدگان","Baz_Tbl_info_natijeBazresi" to "نتایج بازرسی","Baz_Tbl_roydadnegari" to "رویدادنگاری","Baz_Tbl_roydadnegari_hadese" to "ارتباط رویداد و حادثه","Baz_Tbl_roydadnegari_kargah" to "ارتباط رویداد و کارگاه","Baz_Tbl_peymankar" to "پیمانکاران","Baz_Tbl_Komite" to "کمیته‌ها","Baz_Tbl_Komite_ersal" to "ارسال‌های کمیته","Baz_Tbl_Komite_takmili" to "اطلاعات تکمیلی کمیته","Baz_Tbl_komite_bazres" to "بازرسان کمیته","Baz_Tbl_komite_roydadnegari" to "رویدادهای کمیته","Baz_Tbl_amalkard_sayer" to "عملکردهای دیگر","Baz_Tbl_atba" to "اتباع","Baz_Tbl_atba_takmili" to "اطلاعات تکمیلی اتباع","Baz_cf_bazres" to "فهرست بازرسان","Baz_cf_info_sabet" to "اطلاعات ثابت","Baz_cf_masir" to "مسیرها","Baz_Tbl_Delete_Record" to "سوابق حذف‌شده")
    private val groups=linkedMapOf(
        "کارگاه و پیمانکار" to listOf("Baz_Tbl_kargah","Baz_Tbl_peymankar","Baz_Tbl_roydadnegari_kargah"),
        "بازرسی‌ها" to listOf("Baz_Tbl_ghireHadese","Baz_Tbl_info_natijeBazresi","Baz_Tbl_roydadnegari"),
        "حوادث و حادثه‌دیدگان" to listOf("Baz_Tbl_hadese","Baz_Tbl_hadese_dide","Baz_Tbl_roydadnegari_hadese"),
        "اتباع خارجی" to listOf("Baz_Tbl_atba","Baz_Tbl_atba_takmili"),
        "کمیته‌های حفاظت فنی" to listOf("Baz_Tbl_Komite","Baz_Tbl_Komite_ersal","Baz_Tbl_Komite_takmili","Baz_Tbl_komite_bazres","Baz_Tbl_komite_roydadnegari"),
        "آمار و اطلاعات پایه" to listOf("Baz_Tbl_amalkard_sayer","Baz_cf_bazres","Baz_cf_info_sabet","Baz_cf_masir"),
        "سوابق حذف‌شده" to listOf("Baz_Tbl_Delete_Record"))
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);window.decorView.layoutDirection=View.LAYOUT_DIRECTION_RTL;dbFile=File(filesDir,"bazresi_archive.sqlite");openDb();home()}
    private fun d(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun q(s:String)="\""+s.replace("\"","\"\"")+"\""
    private fun title(t:String)=names[t.substringBefore("_1401011478")]?:t.substringBefore("_1401011478")
    private fun label(s:String,size:Float=15f,bold:Boolean=false)=TextView(this).apply{text=s;textSize=size;setTextColor(0xFF202124.toInt());gravity=Gravity.RIGHT or Gravity.CENTER_VERTICAL;setPadding(d(12),d(8),d(12),d(8));layoutDirection=View.LAYOUT_DIRECTION_RTL;if(bold)setTypeface(typeface,Typeface.BOLD)}
    private fun button(s:String,fn:()->Unit)=Button(this).apply{text=s;isAllCaps=false;setOnClickListener{fn()}}
    private fun page(s:String){root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(0xFFF4F6F5.toInt());layoutDirection=View.LAYOUT_DIRECTION_RTL};root.addView(TextView(this).apply{text=s;textSize=19f;setTextColor(-1);setTypeface(typeface,Typeface.BOLD);gravity=Gravity.RIGHT or Gravity.CENTER_VERTICAL;setPadding(d(16),d(15),d(16),d(15));setBackgroundColor(0xFF245B45.toInt())});setContentView(root)}
    private fun body():LinearLayout{val sv=ScrollView(this);val ll=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(10),d(8),d(10),d(20))};sv.addView(ll);root.addView(sv,LinearLayout.LayoutParams(-1,0,1f));return ll}
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    private fun openDb(){db?.close();db=if(dbFile.exists())try{SQLiteDatabase.openDatabase(dbFile.absolutePath,null,SQLiteDatabase.OPEN_READWRITE)}catch(_:Exception){null}else null}
    private fun tables(x:SQLiteDatabase)=buildList{ x.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name",null).use{c->while(c.moveToNext())add(c.getString(0))} }
    private fun cols(x:SQLiteDatabase,t:String)=buildList{x.rawQuery("PRAGMA table_info(${q(t)})",null).use{c->while(c.moveToNext())add(c.getString(1))}}
    private fun count(x:SQLiteDatabase,t:String)=x.rawQuery("SELECT COUNT(*) FROM ${q(t)}",null).use{if(it.moveToFirst())it.getLong(0)else 0L}
    private fun home(){table=null;linkColumn=null;linkValue=null;parentTable=null;relatedWorkplace=null;offset=0;page("سامانه بازرسی کار");val b=body();b.addView(label("نسخه اندروید برای آرشیو و مدیریت اطلاعات بازرسی کار",16f,true));b.addView(label(if(db==null)"پایگاه اطلاعاتی وارد نشده است." else "پایگاه اطلاعاتی فعال است."));b.addView(button("وارد کردن پشتیبان ZIP یا SQLite"){picker(importReq)});b.addView(button("تهیه پشتیبان کامل SQLite"){if(db==null)toast("ابتدا اطلاعات را وارد کنید")else picker(backupReq)});val x=db?:return b.addView(label("فایل BazresiKar_Archive_Import.zip را انتخاب کنید."))
        groups.forEach{(g,base)->val found=tables(x).filter{t->base.contains(t.substringBefore("_1401011478"))};if(found.isNotEmpty()){b.addView(label(g,17f,true));found.forEach{t->b.addView(button("${title(t)}  |  ${count(x,t)} رکورد"){openTable(t)})}}}
        b.addView(label("تعداد جدول‌های موجود: ${tables(x).size}",13f));b.addView(label("پیش از ویرایش یا حذف سوابق، نسخه پشتیبان تهیه کنید. اطلاعات در حافظه خصوصی گوشی ذخیره می‌شود.",12f))}
    private fun picker(req:Int){val i=if(req==backupReq)Intent(Intent.ACTION_CREATE_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type="application/vnd.sqlite3";putExtra(Intent.EXTRA_TITLE,"BazresiKar_Backup.sqlite")}else Intent(Intent.ACTION_OPEN_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type="*/*";putExtra(Intent.EXTRA_MIME_TYPES,arrayOf("application/zip","application/x-sqlite3","application/octet-stream"))};startActivityForResult(i,req)}
    @Deprecated("Document picker callback") override fun onActivityResult(r:Int,c:Int,data:Intent?){super.onActivityResult(r,c,data);if(c!=RESULT_OK||data?.data==null)return;when(r){importReq->importDb(data.data!!);backupReq->backup(data.data!!);csvReq->csv(data.data!!)}}
    private fun importDb(uri:Uri){
        AlertDialog.Builder(this).setTitle("ورود پشتیبان").setMessage("با ورود فایل، بانک فعلی جایگزین می‌شود. ابتدا از اطلاعات فعلی پشتیبان بگیرید. ادامه می‌دهید؟").setNegativeButton("انصراف",null).setPositiveButton("ورود"){_,_->performImport(uri)}.show()
    }
    private fun performImport(uri:Uri){
        val f=File(cacheDir,"import.sqlite");val old=File(filesDir,"bazresi_previous.sqlite")
        try{
            val sig=ByteArray(4);contentResolver.openInputStream(uri).use{requireNotNull(it).read(sig)}
            if(sig[0]==0x50.toByte()&&sig[1]==0x4B.toByte()){
                var ok=false;ZipInputStream(contentResolver.openInputStream(uri)!!).use{z->var e=z.nextEntry;while(e!=null){if(!e.isDirectory&&(e.name.endsWith(".sqlite",true)||e.name.endsWith(".db",true))){FileOutputStream(f).use{z.copyTo(it)};ok=true;break};e=z.nextEntry}};require(ok){"داخل ZIP فایل SQLite پیدا نشد"}
            }else contentResolver.openInputStream(uri).use{src->FileOutputStream(f).use{requireNotNull(src).copyTo(it)}}
            val test=SQLiteDatabase.openDatabase(f.absolutePath,null,SQLiteDatabase.OPEN_READONLY)
            val n=try{require(test.rawQuery("PRAGMA quick_check",null).use{it.moveToFirst()&&it.getString(0)=="ok"}){"بانک سالم نیست"};tables(test).size}finally{test.close()};require(n>0)
            db?.close();db=null
            if(dbFile.exists()){old.delete();require(dbFile.renameTo(old)){"انتقال بانک قبلی انجام نشد"}}
            try{f.copyTo(dbFile,true);openDb();require(db!=null){"بانک جدید باز نشد"}}catch(e:Exception){db?.close();db=null;dbFile.delete();if(old.exists())old.renameTo(dbFile);openDb();throw e}
            toast("اطلاعات با $n جدول وارد شد");home()
        }catch(e:Exception){if(db==null)openDb();toast("خطا در ورود: ${e.message}")}
    }
    private fun backup(uri:Uri){try{db?.close();contentResolver.openOutputStream(uri).use{out->dbFile.inputStream().use{it.copyTo(requireNotNull(out))}};openDb();toast("نسخه پشتیبان ذخیره شد")}catch(e:Exception){openDb();toast("خطا: ${e.message}")}}
    private fun openTable(t:String){table=t;query="";linkColumn=null;linkValue=null;relatedWorkplace=null;offset=0;parentTable=null;render()}
    private fun records(x:SQLiteDatabase,t:String,cs:List<String>, all:Boolean=false):List<Record>{
        val clauses=mutableListOf<String>(); val args=mutableListOf<String>()
        if(query.isNotBlank()){clauses.add("("+cs.joinToString(" OR "){"CAST(${q(it)} AS TEXT) LIKE ?"}+")");repeat(cs.size){args.add("%$query%")}}
        val lc=linkColumn; val lv=linkValue
        if(lc!=null&&lv!=null&&cs.contains(lc)){clauses.add("CAST(${q(lc)} AS TEXT) = ?");args.add(lv)}
        if(relatedWorkplace!=null&&cs.contains("co_kargah")&&linkColumn!="co_kargah"){clauses.add("CAST(\"co_kargah\" AS TEXT) = ?");args.add(relatedWorkplace!!)}
        val where=if(clauses.isEmpty())"" else " WHERE "+clauses.joinToString(" AND ")
        val limit=if(all)"" else " LIMIT 100 OFFSET $offset"
        return buildList{x.rawQuery("SELECT rowid,* FROM ${q(t)}$where ORDER BY rowid DESC$limit",args.toTypedArray()).use{c->while(c.moveToNext()){val m=LinkedHashMap<String,String>();for(i in 1 until c.columnCount)m[c.getColumnName(i)]=if(c.isNull(i))"" else c.getString(i)?:"";add(Record(c.getLong(0),m))}}}
    }
    private fun base(t:String)=t.substringBefore("_1401011478")
    private fun related(t:String,r:Record):List<Triple<String,String,String>>{
        val x=db?:return emptyList();val result=mutableListOf<Triple<String,String,String>>()
        val source=base(t); val k=when(source){
            "Baz_Tbl_kargah"->"co_kargah"
            "Baz_Tbl_hadese"->"co_hadese"
            "Baz_Tbl_ghireHadese"->"t_bazresiFE"
            else->return emptyList()
        }
        val v=r.fields[k]?:return emptyList();if(v.isBlank())return emptyList()
        for(other in tables(x)){
            if(other==t)continue
            val ob=base(other);val cs=cols(x,other)
            if(!cs.contains(k))continue
            if(source=="Baz_Tbl_kargah" && ob in listOf("Baz_Tbl_Delete_Record","Baz_Tbl_kargah"))continue
            if(source=="Baz_Tbl_hadese" && ob !in listOf("Baz_Tbl_hadese_dide","Baz_Tbl_roydadnegari_hadese","Baz_Tbl_info_natijeBazresi"))continue
            if(source=="Baz_Tbl_ghireHadese" && ob!="Baz_Tbl_info_natijeBazresi")continue
            result.add(Triple(other,k,v))
        };return result
    }
    private var relatedWorkplace:String?=null
    private fun openRelated(t:String,k:String,v:String,workplace:String?){parentTable=table;table=t;query="";linkColumn=k;linkValue=v;relatedWorkplace=workplace;offset=0;render()}
    private fun render(){val t=table?:return;val x=db?:return home();page(title(t));val b=body();b.addView(button("بازگشت به بخش‌ها"){home()});if(linkColumn!=null){b.addView(label("نمایش سوابق مرتبط با شناسه ${linkValue}",13f));b.addView(button("نمایش همه رکوردهای این بخش"){openTable(t)})};val search=EditText(this).apply{hint="جست‌وجو در همه فیلدها";setSingleLine(true);setText(query);layoutDirection=View.LAYOUT_DIRECTION_RTL};b.addView(search);b.addView(button("جست‌وجو"){query=search.text.toString().trim();offset=0;render()});b.addView(button("ثبت رکورد جدید"){edit(t,null)});b.addView(button("خروجی CSV (حداکثر ۲۰۰ نتیجه)"){picker(csvReq)});val cs=cols(x,t);b.addView(label("${count(x,t)} رکورد | ${cs.size} فیلد",13f));val rs=records(x,t,cs);rs.forEachIndexed{i,r->val summary=r.fields.entries.filter{it.value.isNotBlank()}.take(4).joinToString(" | "){it.key+": "+it.value.take(55)};val card=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(5),d(5),d(5),d(5));setBackgroundColor(if(i%2==0)0xFFFFFFFF.toInt() else 0xFFEAF0ED.toInt())};card.addView(label("${i+1}. ${summary.ifBlank{"رکورد بدون شرح"}}",13f,true));card.addView(button("مشاهده / ویرایش / گزارش"){detail(t,r)});b.addView(card)};b.addView(label("صفحه ${offset/100+1} | ${rs.size} رکورد",12f));if(offset>0)b.addView(button("صفحه قبل"){offset=(offset-100).coerceAtLeast(0);render()});if(rs.size==100)b.addView(button("صفحه بعد"){offset+=100;render()})}
    private var activeDetail:AlertDialog?=null
    private fun detail(t:String,r:Record){val sc=ScrollView(this);val ll=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(10),d(8),d(10),d(8))};related(t,r).forEach{(other,k,v)->ll.addView(button("سوابق مرتبط: ${title(other)}"){openRelated(other,k,v,r.fields["co_kargah"]);activeDetail?.dismiss()})};r.fields.forEach{(k,v)->ll.addView(label(k,12f,true));ll.addView(label(v.ifBlank{"—"},14f));ll.addView(View(this).apply{setBackgroundColor(0xFFD8DEDA.toInt())},LinearLayout.LayoutParams(-1,d(1)))};if(t.substringBefore("_1401011478")!="Baz_Tbl_Delete_Record")ll.addView(button("حذف رکورد"){confirmDelete(t,r)});sc.addView(ll);val dlg=AlertDialog.Builder(this).setTitle("جزئیات ${title(t)}").setView(sc).setPositiveButton("بستن",null).setNeutralButton("ویرایش",null).setNegativeButton("گزارش / اشتراک",null).create();dlg.setOnShowListener{dlg.getButton(-3).setOnClickListener{dlg.dismiss();edit(t,r)};dlg.getButton(-2).setOnClickListener{share(t,r)}};activeDetail=dlg;dlg.show();dlg.getButton(-3).setOnClickListener{dlg.dismiss();edit(t,r)};dlg.getButton(-2).setOnClickListener{share(t,r)}}
    private fun edit(t:String,r:Record?){val x=db?:return;val cs=cols(x,t);val sc=ScrollView(this);val form=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(d(10),d(8),d(10),d(12))};val edits=LinkedHashMap<String,EditText>();form.addView(label("تاریخ‌ها را با قالب هجری شمسی وارد کنید. نام فنی فیلدها مطابق بانک اصلی است.",12f));cs.forEach{k->form.addView(label(k,12f,true));val e=EditText(this).apply{setText(r?.fields?.get(k)?:if(k==linkColumn)linkValue?:"" else if(k=="co_kargah")relatedWorkplace?:"" else "");textSize=14f;layoutDirection=View.LAYOUT_DIRECTION_RTL;minLines=if(k.contains("report",true)||k.contains("des_",true)||k.contains("matn",true)||k.contains("adress",true))3 else 1;maxLines=if(minLines>1)5 else 1;gravity=Gravity.RIGHT or Gravity.TOP};edits[k]=e;form.addView(e)};sc.addView(form);val dlg=AlertDialog.Builder(this).setTitle(if(r==null)"ثبت رکورد جدید" else "ویرایش رکورد").setView(sc).setPositiveButton("ذخیره",null).setNegativeButton("انصراف",null).create();dlg.setOnShowListener{dlg.getButton(-1).setOnClickListener{try{val v=ContentValues();edits.forEach{(k,e)->v.put(k,e.text.toString().trim())};if(r==null&&edits.values.none{it.text.isNotBlank()}){toast("حداقل یک فیلد را تکمیل کنید");return@setOnClickListener};if(r==null)x.insertOrThrow(t,null,v)else x.update(t,v,"rowid=?",arrayOf(r.id.toString()));dlg.dismiss();toast("اطلاعات ذخیره شد");render()}catch(e:Exception){toast("ذخیره نشد: ${e.message}")}}};dlg.show();dlg.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)}
    private fun confirmDelete(t:String,r:Record){if(t.substringBefore("_1401011478")=="Baz_Tbl_Delete_Record")return toast("حذف سوابق حذف‌شده مجاز نیست");AlertDialog.Builder(this).setTitle("تأیید حذف").setMessage("این رکورد حذف شود؟ پیش از حذف، پشتیبان بگیرید.").setPositiveButton("حذف"){_,_->try{db?.delete(t,"rowid=?",arrayOf(r.id.toString()));toast("رکورد حذف شد");render()}catch(e:Exception){toast("حذف انجام نشد: ${e.message}")}}.setNegativeButton("انصراف",null).show()}
    private fun share(t:String,r:Record){val s=buildString{append("گزارش اطلاعات – ${title(t)}\nشناسه داخلی: ${r.id}\n-------------------------\n");r.fields.forEach{(k,v)->if(v.isNotBlank())append("$k: $v\n")}};val i=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_SUBJECT,title(t));putExtra(Intent.EXTRA_TEXT,s)};startActivity(Intent.createChooser(i,"ارسال یا چاپ از طریق برنامه‌های نصب‌شده"))}
    private fun csv(uri:Uri){try{val t=table?:return;val x=db?:return;val cs=cols(x,t);val rs=records(x,t,cs,true);contentResolver.openOutputStream(uri).use{out->val o=requireNotNull(out);o.write(byteArrayOf(0xEF.toByte(),0xBB.toByte(),0xBF.toByte()));fun cell(s:String)="\"${s.replace("\"","\"\"").replace("\n"," ").replace("\r"," ")}\"";o.write((cs.joinToString(","){cell(it)}+"\r\n").toByteArray(StandardCharsets.UTF_8));rs.forEach{r->o.write((cs.joinToString(","){cell(r.fields[it]?:"")}+"\r\n").toByteArray(StandardCharsets.UTF_8))}};toast("خروجی CSV برای ${rs.size} رکورد ذخیره شد")}catch(e:Exception){toast("خطا در خروجی CSV: ${e.message}")}}
}
