package ums.common;

import java.sql.Time;
import java.text.SimpleDateFormat;

public class CustomTime {

    int seconds;
    int minutes;
    int hours;

    public int getSeconds() {
        return seconds;
    }

    public void setSeconds(int seconds) {
        this.seconds = seconds;
    }

    public int getMinutes() {
        return minutes;
    }

    public void setMinutes(int minutes) {
        this.minutes = minutes;
    }

    public int getHours() {
        return hours;
    }

    public void setHours(int hours) {
        this.hours = hours;
    }

    public CustomTime(int hours, int minutes, int seconds) {
        this.hours = hours;
        this.minutes = minutes;
        this.seconds = seconds;
    }


    public static Time difference(Time pStart, Time pStop) {
        CustomTime start =new CustomTime(pStart.getHours(),pStart.getMinutes(), pStart.getSeconds());
        CustomTime stop =new CustomTime(pStop.getHours(),pStop.getMinutes(), pStop.getSeconds());

        CustomTime diff = new CustomTime(0, 0, 0);

        // if start second is greater
        // convert minute of stop into seconds
        // and add seconds to stop second
        if (start.seconds > stop.seconds) {
            --stop.minutes;
            stop.seconds += 60;
        }

        diff.seconds = stop.seconds - start.seconds;

        // if start minute is greater
        // convert stop hour into minutes
        // and add minutes to stop minutes
        if (start.minutes > stop.minutes) {
            --stop.hours;
            stop.minutes += 60;
        }

        diff.minutes = stop.minutes - start.minutes;
        diff.hours = stop.hours - start.hours;

        return Time.valueOf(diff.hours+":"+diff.minutes+":"+diff.seconds);





    }
}