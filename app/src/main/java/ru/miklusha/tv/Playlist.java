package ru.miklusha.tv;

import java.net.URI;
import java.util.*;
import java.util.regex.*;

public final class Playlist {
    public static final class Channel {
        public final String name, group, url, tvgId;
        public Channel(String name, String group, String url, String tvgId) {
            this.name=name; this.group=group; this.url=url; this.tvgId=tvgId;
        }
    }
    static String attr(String line,String name) {
        Matcher m=Pattern.compile("(?:^|\\s)"+Pattern.quote(name)+"=\"([^\"]*)\"",Pattern.CASE_INSENSITIVE).matcher(line);
        return m.find()?m.group(1).trim():"";
    }
    static int comma(String s) {
        boolean quoted=false;
        for(int i=0;i<s.length();i++) { char c=s.charAt(i); if(c=='\"')quoted=!quoted; else if(c==','&&!quoted)return i; }
        return -1;
    }
    public static boolean validUrl(String value) {
        try { URI u=URI.create(value); return ("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme()))&&u.getHost()!=null; }
        catch(Exception e){return false;}
    }
    public static List<Channel> parse(String data,String base) {
        List<Channel> result=new ArrayList<>(); Set<String> seen=new HashSet<>();
        if(data.contains("#EXT-X-TARGETDURATION")||data.contains("#EXT-X-STREAM-INF")) return result;
        String name="",group="",id="";
        for(String raw:data.replace("\uFEFF", "").split("\\r?\\n")) {
            String line=raw.trim(); if(line.isEmpty()) continue;
            if(line.startsWith("#EXTINF:")) { int i=comma(line); name=i<0?"":line.substring(i+1).trim(); String meta=i<0?line:line.substring(0,i); if(name.isEmpty())name=attr(meta,"tvg-name"); group=attr(meta,"group-title"); id=attr(meta,"tvg-id"); }
            else if(line.startsWith("#EXTGRP:")) group=line.substring(8).trim();
            else if(!line.startsWith("#")) {
                String url=line;
                if(!validUrl(url)&&base!=null)try{url=URI.create(base).resolve(url).toString();}catch(Exception ignored){}
                if(validUrl(url)&&seen.add(url)) result.add(new Channel(name.isEmpty()?"Канал "+(result.size()+1):name,group.isEmpty()?"Другие":group,url,id));
                name="";group="";id="";
            }
        }
        return result;
    }
}
