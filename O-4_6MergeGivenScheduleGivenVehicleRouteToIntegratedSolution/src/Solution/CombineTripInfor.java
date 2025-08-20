package Solution;

import Instance.Instance;

public class CombineTripInfor {
    private int idCombineTrip;
    private int idDriverInCombineTrip;
    private int idVehicleInCombineTrip;

    public CombineTripInfor(int idCombineTrip, int idDriverInCombineTrip, int idVehicleInCombineTrip) {
        this.idCombineTrip = idCombineTrip;
        this.idDriverInCombineTrip = idDriverInCombineTrip;
        this.idVehicleInCombineTrip = idVehicleInCombineTrip;
    }

    public int getIdCombineTrip() {
        return idCombineTrip;
    }

    public int getIdVehicleInCombineTrip() {
        return idVehicleInCombineTrip;
    }

    public int getIdDriverInCombineTrip() {
        return idDriverInCombineTrip;
    }

    @Override
    public String toString() {
        return idCombineTrip +
                " " + idDriverInCombineTrip+" " + idVehicleInCombineTrip;
    }
}
