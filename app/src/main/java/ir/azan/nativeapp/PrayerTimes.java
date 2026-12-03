package ir.azan.nativeapp;

import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Prayer time calculation using the "Tehran" method of the Adhan library that
 * the original app uses: Fajr 17.7 degrees, Maghrib 4.5 degrees below the
 * horizon, high-latitude rule = middle of the night.
 */
public final class PrayerTimes {

    private static final double FAJR_ANGLE = 17.7;
    private static final double MAGHRIB_ANGLE = 4.5;

    public final Date fajr;
    public final Date dhuhr;
    public final Date maghrib;

    private PrayerTimes(Date fajr, Date dhuhr, Date maghrib) {
        this.fajr = fajr;
        this.dhuhr = dhuhr;
        this.maghrib = maghrib;
    }

    public Date timeFor(Prayer prayer) {
        switch (prayer) {
            case ZOHR:
                return dhuhr;
            case MAGHREB:
                return maghrib;
            default:
                return fajr;
        }
    }

    /** Computes prayer times for the calendar day that {@code day} falls in. */
    public static PrayerTimes forDate(Calendar day, double latitude, double longitude, TimeZone tz) {
        Calendar start = (Calendar) day.clone();
        start.setTimeZone(tz);
        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);

        int year = start.get(Calendar.YEAR);
        int month = start.get(Calendar.MONTH) + 1;
        int date = start.get(Calendar.DAY_OF_MONTH);

        double julian = julianDate(year, month, date) - 2451545.0;

        double g = fix360(357.529 + 0.98560028 * julian);
        double q = fix360(280.459 + 0.98564736 * julian);
        double l = fix360(q + 1.915 * sin(g) + 0.020 * sin(2 * g));
        double e = 23.439 - 0.00000036 * julian;

        double ra = fixHour(Math.toDegrees(Math.atan2(cos(e) * sin(l), cos(l))) / 15.0);
        double declination = Math.toDegrees(Math.asin(sin(e) * sin(l)));
        double equationOfTime = q / 15.0 - ra;

        double offsetHours = tz.getOffset(start.getTimeInMillis()) / 3600000.0;
        double noon = 12.0 + offsetHours - longitude / 15.0 - equationOfTime;

        // Twilight angles are below the horizon, hence the negative altitudes.
        double fajrHour = noon - hourAngle(-FAJR_ANGLE, latitude, declination);
        double maghribHour = noon + hourAngle(-MAGHRIB_ANGLE, latitude, declination);

        // High latitude rule: middle of the night.
        double sunriseHour = noon - hourAngle(-0.833, latitude, declination);
        double sunsetHour = noon + hourAngle(-0.833, latitude, declination);
        double night = 24.0 - (sunsetHour - sunriseHour);
        double latestFajr = sunriseHour - night / 2.0;
        if (fajrHour < latestFajr) {
            fajrHour = latestFajr;
        }

        return new PrayerTimes(
                atHour(start, fajrHour),
                atHour(start, noon),
                atHour(start, maghribHour));
    }

    /** Returns the next prayer strictly after {@code now}, even if its adhan is muted. */
    public static Next next(Calendar now, double latitude, double longitude, TimeZone tz) {
        Calendar today = (Calendar) now.clone();
        today.setTimeZone(tz);
        PrayerTimes times = forDate(today, latitude, longitude, tz);
        Prayer[] order = {Prayer.SOBH, Prayer.ZOHR, Prayer.MAGHREB};

        Next best = null;
        for (Prayer prayer : order) {
            Date time = times.timeFor(prayer);
            if (time.after(now.getTime())) {
                best = new Next(prayer, time);
                break;
            }
        }
        if (best != null) return best;

        Calendar tomorrow = (Calendar) today.clone();
        tomorrow.add(Calendar.DAY_OF_MONTH, 1);
        PrayerTimes nextDay = forDate(tomorrow, latitude, longitude, tz);
        for (Prayer prayer : order) {
            return new Next(prayer, nextDay.timeFor(prayer));
        }
        return null;
    }

    public static final class Next {
        public final Prayer prayer;
        public final Date time;

        Next(Prayer prayer, Date time) {
            this.prayer = prayer;
            this.time = time;
        }
    }

    static String formatTime(Date date, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz, Locale.US);
        c.setTime(date);
        int hour = c.get(Calendar.HOUR_OF_DAY);
        int minute = c.get(Calendar.MINUTE);
        int h = hour % 12;
        if (h == 0) h = 12;
        return Ui.fa(String.format(Locale.US, "%d:%02d", h, minute));
    }

    // ----------------------------------------------------------------- helpers

    private static double hourAngle(double altitude, double latitude, double declination) {
        double cosH = (sin(altitude) - sin(latitude) * sin(declination))
                / (cos(latitude) * cos(declination));
        cosH = Math.max(-1.0, Math.min(1.0, cosH));
        return Math.toDegrees(Math.acos(cosH)) / 15.0;
    }

    private static Date atHour(Calendar dayStart, double hours) {
        long millis = Math.round(hours * 3600000.0 / 60000.0) * 60000L;
        return new Date(dayStart.getTimeInMillis() + millis);
    }

    private static double julianDate(int year, int month, int day) {
        if (month <= 2) {
            year -= 1;
            month += 12;
        }
        int a = year / 100;
        int b = 2 - a + a / 4;
        return Math.floor(365.25 * (year + 4716))
                + Math.floor(30.6001 * (month + 1))
                + day + b - 1524.5;
    }

    private static double sin(double degrees) {
        return Math.sin(Math.toRadians(degrees));
    }

    private static double cos(double degrees) {
        return Math.cos(Math.toRadians(degrees));
    }

    private static double fix360(double angle) {
        double result = angle % 360.0;
        return result < 0 ? result + 360.0 : result;
    }

    private static double fixHour(double hour) {
        double result = hour % 24.0;
        return result < 0 ? result + 24.0 : result;
    }

}
