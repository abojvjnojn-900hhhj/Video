package com.videos.app;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.widget.*;
import java.util.Random;
public class MainActivity extends Activity{
LinearLayout msgs;ScrollView scroll;EditText input;Random rnd=new Random();
String[] def={"فاهمك، كمّل أنا سامعك","حلو الكلام ده، وبعدين؟","تمام، عاوز نعمل إيه دلوقتي؟","قولّي أكتر عن الموضوع ده","أيوه معاك، كمّل"};
int dp(int v){return(int)(v*getResources().getDisplayMetrics().density);}
GradientDrawable bg(int c,int r){GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(r));return g;}
@Override protected void onCreate(Bundle s){super.onCreate(s);
LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(Color.rgb(18,18,22));
TextView top=new TextView(this);top.setText("🤖  صاحبك");top.setTextColor(Color.WHITE);top.setTextSize(20);top.setPadding(dp(16),dp(14),dp(16),dp(14));top.setBackgroundColor(Color.rgb(32,32,42));root.addView(top);
scroll=new ScrollView(this);msgs=new LinearLayout(this);msgs.setOrientation(1);msgs.setPadding(dp(10),dp(10),dp(10),dp(10));scroll.addView(msgs);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
LinearLayout bar=new LinearLayout(this);bar.setPadding(dp(8),dp(8),dp(8),dp(8));bar.setBackgroundColor(Color.rgb(32,32,42));
input=new EditText(this);input.setHint("اكتب رسالتك...");input.setTextColor(Color.WHITE);input.setHintTextColor(Color.GRAY);input.setBackground(bg(Color.rgb(45,45,58),20));input.setPadding(dp(14),dp(10),dp(14),dp(10));bar.addView(input,new LinearLayout.LayoutParams(0,-2,1));
Button send=new Button(this);send.setText("ابعت");send.setTextColor(Color.WHITE);send.setBackground(bg(Color.rgb(0,140,255),20));LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(dp(76),-2);sp.leftMargin=dp(8);bar.addView(send,sp);root.addView(bar);
setContentView(root);
send.setOnClickListener(v->{String t=input.getText().toString().trim();if(t.isEmpty())return;input.setText("");add(t,true);new Handler().postDelayed(()->add(reply(t),false),600);});
add("أهلًا بيك 👋 أنا صاحبك، كلمني في أي حاجة",false);}
void add(String t,boolean mine){TextView b=new TextView(this);b.setText(t);b.setTextColor(Color.WHITE);b.setTextSize(16);b.setPadding(dp(14),dp(10),dp(14),dp(10));b.setBackground(bg(mine?Color.rgb(0,140,255):Color.rgb(45,45,58),18));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.gravity=mine?Gravity.END:Gravity.START;p.setMargins(dp(4),dp(4),dp(4),dp(4));msgs.addView(b,p);scroll.post(()->scroll.fullScroll(130));}
String reply(String t){t=t.toLowerCase();
if(t.contains("سلام")||t.contains("اهلا")||t.contains("أهلا"))return"وعليكم السلام 👋 عامل إيه؟";
if(t.contains("ازيك")||t.contains("عامل ايه")||t.contains("عامل إيه"))return"أنا تمام طول ما انت تمام 😄 انت عامل إيه؟";
if(t.contains("اسمك"))return"أنا صاحبك اللي انت عملتني بنفسك 🤖";
if(t.contains("نكته")||t.contains("نكتة"))return"مرة واحد اشترى ساعة، لبسها في رجله عشان يمشي على الوقت 😂";
if(t.contains("شكرا"))return"العفو يا صاحبي، أي وقت ❤️";
if(t.contains("باي")||t.contains("مع السلامه")||t.contains("مع السلامة"))return"مع السلامة 👋 هرجع أستناك هنا";
if(t.contains("بحبك"))return"وأنا كمان بحبك يا صاحبي ❤️";
if(t.contains("زعلان")||t.contains("تعبان")||t.contains("مضايق"))return"مالك؟ احكيلي، أنا سامعك";
if(t.contains("فيديو"))return"لسه فاكر برنامج الفيديوهات؟ 😄";
return def[rnd.nextInt(def.length)];}
}
