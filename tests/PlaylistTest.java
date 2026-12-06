package ru.miklusha.tv;
public class PlaylistTest {
 public static void main(String[] args) {
  var p=Playlist.parse("\uFEFF#EXTM3U\r\n#EXTINF:-1 tvg-id=\"a\" group-title=\"Новости, мир\",Первый\r\nhttps://example.com/1.m3u8\n#EXTINF:-1,Второй\n2.m3u8\nhttps://example.com/1.m3u8\nfile:///bad\n", "https://example.com/list.m3u");
  assert p.size()==2; assert p.get(0).name.equals("Первый"); assert p.get(0).group.equals("Новости, мир"); assert p.get(0).tvgId.equals("a"); assert p.get(1).url.equals("https://example.com/2.m3u8");
  assert Playlist.parse("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=200\nhttps://example.com/video.m3u8",null).isEmpty();
  assert !Playlist.validUrl("javascript:bad"); assert !Playlist.validUrl("https://");
  System.out.println("Playlist tests passed");
 }
}
