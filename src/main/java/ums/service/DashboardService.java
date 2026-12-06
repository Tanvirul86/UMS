package ums.service;

import ums.model.DashboardStats;
import ums.model.auth.AuthUser;

public interface DashboardService {

    /** Numbers for the home dashboard, as seen by the given (logged-in) user. */
    DashboardStats build(AuthUser user);

    /** Short rank for display ("Maj" for Major): the rank's short name, else a standard abbreviation; null if unknown. */
    String rankLabel(Long rankId);

    /** A readable role name for the user (e.g. "Administrator"). */
    String designation(AuthUser user);
}
