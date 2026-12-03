package ir.azan.nativeapp;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

public class PrayerMathTest {

    private static final double TEHRAN_LAT = 35.6892;
    private static final double TEHRAN_LNG = 51.389;

    private Calendar day(int year, int month, int date) {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tehran"));
        calendar.set(year, month - 1, date, 0, 0, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar;
    }

    private int minutesOfDay(Date date) {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tehran"));
        calendar.setTime(date);
        return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE);
    }

    @Test
    public void tehranWinterTimesAreInExpectedOrderAndRange() {
        PrayerTimes times = PrayerTimes.forDate(day(2026, 12, 2),
                TEHRAN_LAT, TEHRAN_LNG, TimeZone.getTimeZone("Asia/Tehran"));

        int fajr = minutesOfDay(times.fajr);
        int dhuhr = minutesOfDay(times.dhuhr);
        int maghrib = minutesOfDay(times.maghrib);

        assertTrue("fajr " + fajr, fajr >= 3 * 60 && fajr <= 6 * 60 + 30);
        assertTrue("dhuhr " + dhuhr, dhuhr >= 11 * 60 && dhuhr <= 12 * 60 + 30);
        assertTrue("maghrib " + maghrib, maghrib >= 16 * 60 && maghrib <= 18 * 60);
        assertTrue(fajr < dhuhr && dhuhr < maghrib);
    }

    @Test
    public void summerNoonIsLaterThanWinterNoon() {
        PrayerTimes winter = PrayerTimes.forDate(day(2026, 12, 2),
                TEHRAN_LAT, TEHRAN_LNG, TimeZone.getTimeZone("Asia/Tehran"));
        PrayerTimes summer = PrayerTimes.forDate(day(2026, 6, 21),
                TEHRAN_LAT, TEHRAN_LNG, TimeZone.getTimeZone("Asia/Tehran"));
        assertTrue(minutesOfDay(summer.dhuhr) > minutesOfDay(winter.dhuhr));
    }
}
