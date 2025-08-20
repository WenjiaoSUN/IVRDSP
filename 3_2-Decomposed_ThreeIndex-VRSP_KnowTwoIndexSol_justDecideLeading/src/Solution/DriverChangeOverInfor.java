package Solution;

public class DriverChangeOverInfor {
    private int idDriver;
    private int idFirstTrip;
    private int idSecondTrip;

    public DriverChangeOverInfor(int idDriver, int idFirstTrip, int idSecondTrip) {
        this.idDriver = idDriver;
        this.idFirstTrip = idFirstTrip;
        this.idSecondTrip = idSecondTrip;
    }

    public int getIdDriver() {
        return idDriver;
    }

    public void setIdDriver(int idDriver) {
        this.idDriver = idDriver;
    }

    public int getIdFirstTrip() {
        return idFirstTrip;
    }

    public void setIdFirstTrip(int idFirstTrip) {
        this.idFirstTrip = idFirstTrip;
    }

    public int getIdSecondTrip() {
        return idSecondTrip;
    }

    public void setIdSecondTrip(int idSecondTrip) {
        this.idSecondTrip = idSecondTrip;
    }

    @Override
    public String toString() {
        return idDriver + " " + idFirstTrip + " " + idSecondTrip;
    }


}
