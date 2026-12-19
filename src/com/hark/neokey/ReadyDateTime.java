package com.hark.neokey;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Fixed Gregorian templates. Caller snapshots one explicit instant and device time zone. */
final class ReadyDateTime {
    enum Format {
        ISO_DATE("yyyy-MM-dd"), DAY_FIRST("dd/MM/yyyy"), TIME_24H("HH:mm"), DATE_TIME("yyyy-MM-dd HH:mm");
        final String pattern;
        Format(String pattern){this.pattern=pattern;}
    }

    static final class Snapshot {
        final String zoneId;
        private final String[] values;
        private Snapshot(String zoneId,String[] values){this.zoneId=zoneId;this.values=values;}
        String value(Format format){return format==null?null:values[format.ordinal()];}
    }

    /** Render all choices from the same timestamp and a defensive time-zone copy. */
    static Snapshot snapshot(long millis, TimeZone zone, boolean indic) {
        if(zone==null)return null;
        TimeZone frozen=(TimeZone)zone.clone();
        Format[] formats=Format.values();
        String[] variants=new String[formats.length];
        for(Format f:formats)variants[f.ordinal()]=render(millis,frozen,f,indic);
        return new Snapshot(frozen.getID(),variants);
    }

    static String render(long millis, TimeZone zone, Format format, boolean indic) {
        if (zone == null || format == null) return null;
        SimpleDateFormat sdf = new SimpleDateFormat(format.pattern, Locale.US);
        sdf.setTimeZone(zone);
        return DigitTarget.convert(sdf.format(new Date(millis)), indic);
    }
    private ReadyDateTime() { }
}
