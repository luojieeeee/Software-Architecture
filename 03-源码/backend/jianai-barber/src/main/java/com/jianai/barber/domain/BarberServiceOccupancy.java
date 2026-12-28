package com.jianai.barber.domain;

import java.util.Collection;
import java.util.Set;

/** Reads current service occupancy separately from the barber's roster status. */
public interface BarberServiceOccupancy {
    Set<Long> servingBarberIds(Collection<Long> barberIds);
}
