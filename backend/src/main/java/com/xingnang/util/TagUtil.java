package com.xingnang.util;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class TagUtil {

    public static final String ALL = "通用";
    public static final List<String> SEASONS = Arrays.asList("春", "夏", "秋", "冬");
    public static final List<String> ACTIVITIES = Arrays.asList("城市观光", "海边", "游泳", "登山", "商务", "探亲", "其他");
    public static final List<String> TRANSPORTS = Arrays.asList("飞机", "高铁", "自驾", "其他");

    private TagUtil() {
    }

    public static List<String> split(String csv) {
        List<String> list = new ArrayList<String>();
        if (csv == null) {
            return list;
        }
        for (String part : csv.split(",")) {
            String value = part.trim();
            if (value.length() > 0 && !list.contains(value)) {
                list.add(value);
            }
        }
        return list;
    }

    public static String join(Collection<String> values) {
        if (values == null) {
            return "";
        }
        return String.join(",", values);
    }

    public static boolean matches(String csv, Collection<String> values) {
        List<String> tags = split(csv);
        if (tags.contains(ALL)) {
            return true;
        }
        if (values == null) {
            return false;
        }
        for (String value : values) {
            if (tags.contains(value)) {
                return true;
            }
        }
        return false;
    }

    public static List<String> intersect(String csv, Collection<String> values) {
        List<String> result = new ArrayList<String>();
        List<String> tags = split(csv);
        if (values != null) {
            for (String value : values) {
                if (tags.contains(value) && !result.contains(value)) {
                    result.add(value);
                }
            }
        }
        return result;
    }

    /**
     * 按出发至返程覆盖的月份推导季节（3-5 春，6-8 夏，9-11 秋，12/1/2 冬）。
     */
    public static List<String> seasonsOf(LocalDate start, LocalDate end) {
        Set<String> result = new LinkedHashSet<String>();
        if (start == null) {
            return new ArrayList<String>(result);
        }
        LocalDate cursor = start.withDayOfMonth(1);
        LocalDate last = (end == null ? start : end).withDayOfMonth(1);
        int guard = 0;
        while (!cursor.isAfter(last) && guard < 24) {
            result.add(seasonOfMonth(cursor.getMonthValue()));
            cursor = cursor.plusMonths(1);
            guard++;
        }
        if (result.isEmpty()) {
            result.add(seasonOfMonth(start.getMonthValue()));
        }
        List<String> ordered = new ArrayList<String>();
        for (String season : SEASONS) {
            if (result.contains(season)) {
                ordered.add(season);
            }
        }
        return ordered;
    }

    public static String seasonOfMonth(int month) {
        if (month >= 3 && month <= 5) {
            return "春";
        }
        if (month >= 6 && month <= 8) {
            return "夏";
        }
        if (month >= 9 && month <= 11) {
            return "秋";
        }
        return "冬";
    }

    public static boolean overlap(Collection<String> activities, String csv) {
        if (activities == null || activities.isEmpty()) {
            return false;
        }
        List<String> tags = split(csv);
        for (String activity : activities) {
            if (tags.contains(activity)) {
                return true;
            }
        }
        return false;
    }
}
