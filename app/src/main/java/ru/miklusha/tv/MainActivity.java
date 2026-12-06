package ru.miklusha.tv;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class MainActivity extends Activity {
    private static final int BG=0xff10151e, PANEL=0xff1a2534, ACCENT=0xff62dfca, FG=0xfff0f5fc, MUTED=0xffa4b5c9;
    private static final int PICK=91, LIMIT=8*1024*1024;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final List<Playlist.Channel> all=new ArrayList<>(), shown=new ArrayList<>();
    private final Set<String> favorites=new HashSet<>();
    private android.content.SharedPreferences prefs;
    private ExoPlayer player;
    private PlayerView video;
    private LinearLayout side, top, bottom, rows;
    private TextView title, status, count;
    private Button favorite, full, retry, filter;
    private ScrollView scroll;
    private Playlist.Channel current;
    private boolean fullscreen=false, loading=false, active=false;
    private String group="Все", query="";
    private String source="";
    private int dp(float x){return (int)(getResources().getDisplayMetrics().density*x+.5f);}
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);immersive();prefs=getSharedPreferences("tv",MODE_PRIVATE);favorites.addAll(prefs.getStringSet("favorites",Collections.emptySet()));source=prefs.getString("source","");restore();build();render();if(current!=null){title.setText(current.name);favorite.setText(favorites.contains(current.url)?"★ Избранное":"☆ Избранное");}else status.setText("Добавьте IPTV-плейлист или откройте тестовое видео в меню «Источник».");}
    private void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);}
    @Override public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)immersive();}
    private TextView text(String s,int sp,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);return t;}
    private GradientDrawable shape(int color,int stroke){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(7));if(stroke!=0)d.setStroke(dp(2),stroke);return d;}
    private StateListDrawable bg(){StateListDrawable d=new StateListDrawable();d.addState(new int[]{android.R.attr.state_focused},shape(0xff27554e,ACCENT));d.addState(new int[]{android.R.attr.state_pressed},shape(0xff27554e,ACCENT));d.addState(new int[]{},shape(PANEL,0));return d;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private Button button(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setTextSize(15);b.setTextColor(FG);b.setAllCaps(false);b.setGravity(Gravity.CENTER);b.setPadding(dp(10),dp(4),dp(10),dp(4));b.setMinHeight(dp(44));b.setMinimumHeight(dp(44));b.setBackground(bg());b.setFocusable(true);b.setOnClickListener(v->action.run());return b;}
    private void addButton(LinearLayout parent,Button b,float weight){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(weight>0?0:-2,dp(46),weight);lp.setMargins(dp(3),dp(3),dp(3),dp(3));parent.addView(b,lp);}
    private void build(){
        LinearLayout root=column();root.setBackgroundColor(BG);root.setPadding(dp(22),dp(12),dp(22),dp(12));setContentView(root);
        top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);root.addView(top,new LinearLayout.LayoutParams(-1,dp(52)));
        TextView logo=text("MIKLUSHA  TV",23,ACCENT);logo.setTypeface(null,Typeface.BOLD);top.addView(logo,new LinearLayout.LayoutParams(0,-2,1));
        addButton(top,button("Источник",this::sources),0);addButton(top,button("Поиск",this::search),0);filter=button("Категории",this::groups);addButton(top,filter,0);addButton(top,button("★",()->{group=group.equals("★ Избранное")?"Все":"★ Избранное";query="";render();}),0);
        LinearLayout body=new LinearLayout(this);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        side=column();LinearLayout.LayoutParams sl=new LinearLayout.LayoutParams(dp(270),-1);sl.setMargins(0,dp(8),dp(12),0);body.addView(side,sl);
        count=text("Каналы",14,MUTED);count.setPadding(dp(7),dp(3),0,dp(7));side.addView(count);
        scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);scroll.setFocusable(false);side.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));rows=column();scroll.addView(rows);
        LinearLayout main=column();body.addView(main,new LinearLayout.LayoutParams(0,-1,1));
        title=text("Прямой эфир",20,FG);title.setTypeface(null,Typeface.BOLD);title.setPadding(dp(4),dp(4),0,dp(5));main.addView(title);
        video=new PlayerView(this);video.setUseController(false);video.setFocusable(false);video.setBackgroundColor(Color.BLACK);main.addView(video,new LinearLayout.LayoutParams(-1,0,1));
        status=text("",14,MUTED);status.setPadding(dp(4),dp(4),dp(4),0);status.setMaxLines(2);main.addView(status);
        bottom=new LinearLayout(this);main.addView(bottom);
        favorite=button("☆ Избранное",this::toggleFavorite);addButton(bottom,favorite,1);retry=button("Повтор",()->{if(current!=null)play(current);});addButton(bottom,retry,1);full=button("На весь экран",()->setFull(!fullscreen));addButton(bottom,full,1);
        top.getChildAt(1).requestFocus();
    }
    private void render(){shown.clear();rows.removeAllViews();String q=query.toLowerCase(Locale.ROOT);for(Playlist.Channel c:all){if(!group.equals("Все")&&(group.equals("★ Избранное")?!favorites.contains(c.url):!group.equals(c.group)))continue;if(!c.name.toLowerCase(Locale.ROOT).contains(q))continue;shown.add(c);Button b=button((favorites.contains(c.url)?"★ ":"")+(current!=null&&c.url.equals(current.url)?"▶ ":"")+c.name,()->play(c));b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);b.setSingleLine(true);b.setEllipsize(android.text.TextUtils.TruncateAt.END);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.setMargins(dp(3),dp(2),dp(3),dp(2));rows.addView(b,lp);}
        count.setText(group+" · "+shown.size()+(query.isEmpty()?"":" · "+query));if(shown.isEmpty()){TextView empty=text("Нет каналов в списке",15,MUTED);empty.setPadding(dp(8),dp(12),0,0);rows.addView(empty);} }
    private void focusCurrent(){for(int i=0;i<shown.size();i++)if(current!=null&&shown.get(i).url.equals(current.url)){rows.getChildAt(i).requestFocus();return;}if(!shown.isEmpty())rows.getChildAt(0).requestFocus();else top.getChildAt(1).requestFocus();}
    private void setFull(boolean value){fullscreen=value;side.setVisibility(value?View.GONE:View.VISIBLE);top.setVisibility(value?View.GONE:View.VISIBLE);title.setVisibility(value?View.GONE:View.VISIBLE);status.setVisibility(value?View.GONE:View.VISIBLE);bottom.setVisibility(value?View.GONE:View.VISIBLE);if(value){video.setFocusable(true);video.requestFocus();}else{video.setFocusable(false);focusCurrent();}}
    private void makePlayer(){if(player!=null)return;player=new ExoPlayer.Builder(this).build();video.setPlayer(player);player.addListener(new Player.Listener(){@Override public void onPlaybackStateChanged(int state){if(state==Player.STATE_BUFFERING)status.setText("Подключение…");if(state==Player.STATE_READY)status.setText("Воспроизведение · "+(current==null?"":current.group));if(state==Player.STATE_ENDED)status.setText("Трансляция завершена. Нажмите «Повтор».");}@Override public void onPlayerError(PlaybackException e){String msg="Не удалось открыть поток ("+e.getErrorCodeName()+"). Проверьте источник и интернет.";status.setText(msg);if(fullscreen){setFull(false);} }});}
    private void play(Playlist.Channel c){current=c;title.setText(c.name);favorite.setText(favorites.contains(c.url)?"★ Избранное":"☆ Избранное");prefs.edit().putString("last",c.url).apply();makePlayer();player.setMediaItem(MediaItem.fromUri(c.url));player.prepare();player.play();status.setText("Подключение…");if(!fullscreen){render();focusCurrent();}}
    @Override protected void onStart(){super.onStart();active=true;if(current!=null)play(current);}
    @Override protected void onStop(){active=false;if(player!=null){video.setPlayer(null);player.release();player=null;}super.onStop();}
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
    private void toggleFavorite(){if(current==null){toast("Сначала выберите канал");return;}if(!favorites.add(current.url))favorites.remove(current.url);prefs.edit().putStringSet("favorites",new HashSet<>(favorites)).apply();favorite.setText(favorites.contains(current.url)?"★ Избранное":"☆ Избранное");render();favorite.requestFocus();}
    private void switchChannel(int delta){List<Playlist.Channel> list=shown.isEmpty()?all:shown;if(list.isEmpty())return;int i=-1;for(int j=0;j<list.size();j++)if(current!=null&&list.get(j).url.equals(current.url)){i=j;break;}int next=i<0?(delta>0?0:list.size()-1):((i+delta)%list.size()+list.size())%list.size();play(list.get(next));}
    @Override public boolean dispatchKeyEvent(KeyEvent e){if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){int k=e.getKeyCode();if(k==KeyEvent.KEYCODE_CHANNEL_UP||(fullscreen&&k==KeyEvent.KEYCODE_DPAD_UP)){switchChannel(1);return true;}if(k==KeyEvent.KEYCODE_CHANNEL_DOWN||(fullscreen&&k==KeyEvent.KEYCODE_DPAD_DOWN)){switchChannel(-1);return true;}if(fullscreen&&(k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER)){setFull(false);return true;}if(k==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE&&player!=null){if(player.isPlaying())player.pause();else player.play();return true;}}return super.dispatchKeyEvent(e);}
    @Override public void onBackPressed(){if(fullscreen){setFull(false);return;}if(!group.equals("Все")||!query.isEmpty()){group="Все";query="";render();focusCurrent();return;}super.onBackPressed();}
    private void search(){prompt("Поиск каналов",query,v->{query=v.trim();render();focusCurrent();});}
    private void groups(){LinkedHashSet<String> g=new LinkedHashSet<>();g.add("Все");g.add("★ Избранное");for(Playlist.Channel c:all)g.add(c.group);String[] a=g.toArray(new String[0]);new AlertDialog.Builder(this).setTitle("Категории").setItems(a,(d,i)->{group=a[i];query="";render();focusCurrent();}).show();}
    private interface Answer{void accept(String s);}
    private void prompt(String label,String initial,Answer answer){EditText edit=new EditText(this);edit.setSingleLine(true);edit.setText(initial);edit.setSelectAllOnFocus(true);edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT);AlertDialog dialog=new AlertDialog.Builder(this).setTitle(label).setView(edit).setNegativeButton("Отмена",null).setPositiveButton("Готово",(d,w)->answer.accept(edit.getText().toString())).create();dialog.getWindow();dialog.show();edit.requestFocus();if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);}
    private void sources(){String[] choices={"Импорт M3U по ссылке","Импорт M3U из файла","Обновить список по ссылке","Добавить один канал (URL)","Открыть тестовое видео"};new AlertDialog.Builder(this).setTitle("Источник каналов").setItems(choices,(d,i)->{switch(i){case 0:prompt("Ссылка на M3U",source,this::loadUrl);break;case 1:pick();break;case 2:if(source.isEmpty())toast("Сначала укажите ссылку");else loadUrl(source);break;case 3:prompt("Название канала","",name->prompt("HTTP(S) адрес потока","",url->{if(!Playlist.validUrl(url.trim())){toast("Неверная ссылка");return;}addChannel(new Playlist.Channel(name.trim().isEmpty()?"Мой канал":name.trim(),"Мои каналы",url.trim(),""));}));break;case 4:addChannel(new Playlist.Channel("Тестовое видео (не телеканал)","Демо","https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",""));break;}}).show();}
    private void addChannel(Playlist.Channel c){for(Playlist.Channel x:all)if(x.url.equals(c.url)){group="Все";query="";play(x);return;}all.add(c);save();group="Все";query="";play(c);}
    private void pick(){try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");startActivityForResult(i,PICK);}catch(ActivityNotFoundException e){toast("На ТВ нет файлового менеджера. Используйте ссылку M3U.");}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==PICK&&result==RESULT_OK&&data!=null&&data.getData()!=null){Uri uri=data.getData();load(()->{try(InputStream in=getContentResolver().openInputStream(uri)){return new ImportResult(read(in),null);}},"");}}
    private static class ImportResult{String text,base;ImportResult(String text,String base){this.text=text;this.base=base;}}
    private void loadUrl(String value){String url=value.trim();if(!Playlist.validUrl(url)){toast("Нужна корректная ссылка HTTP(S)");return;}load(()->{HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();conn.setConnectTimeout(12000);conn.setReadTimeout(15000);try{if(conn.getResponseCode()!=200)throw new IOException("HTTP "+conn.getResponseCode());try(InputStream in=conn.getInputStream()){return new ImportResult(read(in),conn.getURL().toString());}}finally{conn.disconnect();}},url);}
    private static String read(InputStream in)throws IOException{if(in==null)throw new IOException("Пустой файл");ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>LIMIT)throw new IOException("Список слишком большой");out.write(b,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}
    private void load(Callable<ImportResult> task,String newSource){if(loading){toast("Импорт уже идёт");return;}loading=true;status.setText("Загрузка списка…");worker.submit(()->{try{ImportResult result=task.call();List<Playlist.Channel> channels=Playlist.parse(result.text,result.base);if(channels.isEmpty())throw new IOException("Нет поддерживаемых каналов");runOnUiThread(()->{if(isDestroyed())return;loading=false;source=newSource;String last=current==null?"":current.url;all.clear();all.addAll(channels);current=null;for(Playlist.Channel c:all)if(c.url.equals(last)){current=c;break;}if(current==null)current=all.get(0);group="Все";query="";save();render();if(active)play(current);status.setText("Загружено каналов: "+all.size());});}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;loading=false;status.setText("Импорт не удался. Проверьте формат M3U и доступность ссылки.");});}});}
    private void save(){try{JSONArray a=new JSONArray();for(Playlist.Channel c:all){JSONObject j=new JSONObject();j.put("name",c.name);j.put("group",c.group);j.put("url",c.url);j.put("id",c.tvgId);a.put(j);}prefs.edit().putString("channels",a.toString()).putString("source",source).apply();}catch(JSONException ignored){}}
    private void restore(){try{JSONArray a=new JSONArray(prefs.getString("channels","[]"));String last=prefs.getString("last","");for(int i=0;i<a.length();i++){JSONObject j=a.getJSONObject(i);Playlist.Channel c=new Playlist.Channel(j.getString("name"),j.getString("group"),j.getString("url"),j.optString("id"));all.add(c);if(c.url.equals(last))current=c;}if(current==null&&!all.isEmpty())current=all.get(0);}catch(JSONException ignored){}}
    private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();}
}
