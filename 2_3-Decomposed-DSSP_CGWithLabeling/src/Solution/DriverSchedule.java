package Solution;

import Instance.Instance;
import Instance.InstanceReader;
import Instance.TripWithWorkingStatus;

import java.util.ArrayList;
import java.util.Arrays;

public class DriverSchedule {
    //    private int idOfSchedule;//k
    private int idOfDepot;
    private int indexDepotAsStartingPoint;
    private int indexDepotAsEndingPoint;
    private ArrayList<TripWithWorkingStatus> schedule;
    private int nbDriverSchedules;

    private Instance instance;

    public DriverSchedule(Instance instance) {
        this.idOfDepot = Integer.MAX_VALUE;
        this.indexDepotAsStartingPoint = Integer.MAX_VALUE;
        this.indexDepotAsEndingPoint = Integer.MAX_VALUE;
        this.schedule = new ArrayList<>();
        this.nbDriverSchedules = 1;
        this.instance = instance;
    }

    public int getIdOfDepot() {
        return idOfDepot;
    }

    public void setIdOfDepot(int idOfDepot) {
        this.idOfDepot = idOfDepot;
    }

    public int getIndexDepotAsStartingPoint() {
        return indexDepotAsStartingPoint;
    }

    public void setIndexDepotAsStartingPoint(int indexDepotAsStartingPoint) {
        this.indexDepotAsStartingPoint = indexDepotAsStartingPoint;
    }

    public int getIndexDepotAsEndingPoint() {
        return indexDepotAsEndingPoint;
    }

    public void setIndexDepotAsEndingPoint(int indexDepotAsEndingPoint) {
        this.indexDepotAsEndingPoint = indexDepotAsEndingPoint;
    }


//    public int getIdOfSchedule() {
//        return idOfSchedule;
//    }
//
//    public void setIdOfSchedule(int idOfSchedule) {
//        this.idOfSchedule = idOfSchedule;
//    }

    public ArrayList<TripWithWorkingStatus> getSchedule() {
        return schedule;
    }

    public void setSchedule(ArrayList<TripWithWorkingStatus> schedule) {
        this.schedule = schedule;
    }

    public int getCoefficientA(int i) {
        int a_k_i = 0;// whether trip i showed up in the selected schedules;
        for (int l = 0; l < this.schedule.size(); l++) {
            TripWithWorkingStatus tripWithWorkingStatus= this.schedule.get(l);
            int idOfTrip =tripWithWorkingStatus.getIdOfTrip();
            if (idOfTrip == i) {
                a_k_i = 1;
                break;
            }
        }
        return a_k_i;
    }

    public int getCoefficientG(int i) {
        int g_k_i = 0;// whether trip i is driving in this schedule;
        for (int l = 0; l < this.schedule.size(); l++) {
            TripWithWorkingStatus tripWithWorkingStatus=this.schedule.get(l);
            int idOfTrip = tripWithWorkingStatus.getIdOfTrip();
            if (idOfTrip == i) {
                boolean whetherDriving = tripWithWorkingStatus.getDrivingStatus();
                if (whetherDriving == true) {
                    g_k_i = 1;
                } else {
                    g_k_i = 0;
                }
            }
        }
        return g_k_i;
    }

    public int getCoefficientForShortConnectionB(int i, int j) {//Pay attention here (i,j)only for short Connection
        int b_k_i_j = 0;
        for (int l = 0; l < this.schedule.size() - 1; l++) {
            int firstId = this.schedule.get(l).getIdOfTrip();
            int secondId = this.schedule.get(l + 1).getIdOfTrip();
            if (firstId == i && secondId == j) {
                b_k_i_j = 1;
            }
        }
        return b_k_i_j;
    }

    public int getCostC() {

        int c_k = (int) instance.getFixedCostForDriver();//fixed + idleTime cost+ changeover

        for (int l = 0; l < this.getSchedule().size() - 1; l++) {
            int firstId = this.getSchedule().get(l).getIdOfTrip();
            int secondId = this.getSchedule().get(l + 1).getIdOfTrip();
            boolean whetherDrivingInFirstTrip = this.getSchedule().get(l).getDrivingStatus();
            boolean whetherDrivingInSecondTrip = this.getSchedule().get(l + 1).getDrivingStatus();
            if (instance.getConnectionTime(firstId, secondId) <=instance.getMaxPlanTime()) {
                c_k = (int) (c_k + instance.getIdleTimeCostForDriver(firstId, secondId));
               // System.out.println("check getCostC in driver schedule " +c_k);

            }

            if (whetherDrivingInFirstTrip != whetherDrivingInSecondTrip) {
                c_k = (int) (c_k + instance.getCostForChangeOver());
               // System.out.println("check getCostC in driver schedule class "+ c_k);
            }

        }
        return c_k;
    }


    public void addTripWithWorkingStatusInSchedule(TripWithWorkingStatus tripWithWorkingStatus) {
        this.schedule.add(tripWithWorkingStatus);
    }

    public int getNbDriverSchedules() {
        return nbDriverSchedules;
    }

    public void addNbSchedule(int nbDriverScheduleToAdd) {
        this.nbDriverSchedules = this.nbDriverSchedules + nbDriverScheduleToAdd;
    }

    public boolean isTheSame(DriverSchedule driverSchedule) {
        if (driverSchedule == null) return false;
        if (this.schedule.size() != driverSchedule.getSchedule().size()) {
            return false;
        }
        for (int i = 0; i < driverSchedule.getSchedule().size(); i++) {
            int idOfTripInThisSchedule = this.schedule.get(i).getIdOfTrip();
            boolean whetherDriving1 = this.schedule.get(i).getDrivingStatus();
            int idOfTripInParameterSchedule = driverSchedule.getSchedule().get(i).getIdOfTrip();
            boolean whetherDriving2 = driverSchedule.getSchedule().get(i).getDrivingStatus();
            if (idOfTripInThisSchedule != idOfTripInParameterSchedule || whetherDriving1 != whetherDriving2) {
                return false;
            }
        }
        return true;
    }

    public boolean whetherTripPresent(int idOfTrip) {
        boolean whetherTripPresent = false;
        for (int l = 0; l < this.schedule.size(); l++) {
            int id = this.schedule.get(l).getIdOfTrip();
            if (id == idOfTrip) {
                whetherTripPresent = true;
            }
        }
        return whetherTripPresent;
    }

    public boolean whetherStatusDriving(int idOfTrip) {//
        boolean whetherTripDriving = false;
        if (this.whetherTripPresent(idOfTrip)) {
            for (int l = 0; l < this.schedule.size(); l++) {
                if (this.schedule.get(l).getIdOfTrip() == idOfTrip) {
                    whetherTripDriving = this.schedule.get(l).getDrivingStatus();
                }
            }

        }
        return whetherTripDriving;

    }

    public boolean whetherArcExist(int idFormerTrip, int idLatterTrip) {
        boolean whetherTripExist = false;
        for (int l = 0; l < this.schedule.size() - 1; l++) {
            int idFirsTrip = this.schedule.get(l).getIdOfTrip();
            int idSecondTrip = this.schedule.get(l + 1).getIdOfTrip();
            if (idFirsTrip == idFormerTrip && idSecondTrip == idLatterTrip) {
                whetherTripExist = true;
            }
        }
        return whetherTripExist;
    }

    public double getReducedCost(double[] dualForConstraintNbDriver, double[] dualForConstraintOneDriving, double[][] dualForLinkShortConnection,
                                 double dualForAvailableNbDriver) {
        double reducedCost = this.getCostC() - dualForAvailableNbDriver;

        for (int l = 0; l < this.schedule.size(); l++) {
            int idOfTrip = this.schedule.get(l).getIdOfTrip();
            for (int i = 0; i < instance.getNbTrips(); i++) {
                if (idOfTrip == i) {
                    if (whetherTripPresent(i)) {
                        reducedCost = reducedCost - dualForConstraintNbDriver[i];

                        if (whetherStatusDriving(i)) {
                            reducedCost = reducedCost - dualForConstraintOneDriving[i];

                        }
                    }
                }
            }

        }

        for (int f = 0; f < this.schedule.size() - 1; f++) {
            int idFirst = this.schedule.get(f).getIdOfTrip();
            int idSecond = this.schedule.get(f + 1).getIdOfTrip();
            for (int i = 0; i < instance.getNbTrips(); i++) {
                for (int j = 0; j < instance.getNbTrips(); j++) {
                    if (idFirst == i && idSecond == j) {
                        if (whetherArcExist(i, j)) {
                            if (instance.getConnectionTime(i, j) == instance.getShortConnectionTimeForDriver()) {
                                reducedCost = reducedCost - dualForLinkShortConnection[i][j];
                            }
                        }
                    }
                }
            }
        }
        return reducedCost;
    }

    public void setNbDriverSchedules(int nbDriverSchedules) {
        this.nbDriverSchedules = nbDriverSchedules;
    }

    @Override
    public String toString() {
        String s = idOfDepot + " " + indexDepotAsStartingPoint + " ";
        for (int l = 0; l < this.schedule.size(); l++) {
            s += this.schedule.get(l).getIdOfTrip() + " " + this.schedule.get(l).getDrivingStatus() + " ";
        }
        s += indexDepotAsEndingPoint + "\n";
        return s;
    }

    public static void main(String[] args) {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips020_combPer0.1.txt");//test vehicle example
        //inst_nbCity20_Size300_Day3_nbTrips300_combPer0.1
        Instance instance = reader.readFile(); //this will  read the file
        System.out.println(instance);
        TripWithWorkingStatus tripWithWorkingStatus0 = new TripWithWorkingStatus( instance.getTrip(0), true);
        TripWithWorkingStatus tripWithWorkingStatus8 = new TripWithWorkingStatus( instance.getTrip(8), false);
        TripWithWorkingStatus tripWithWorkingStatus9 = new TripWithWorkingStatus( instance.getTrip(9), true);
        TripWithWorkingStatus tripWithWorkingStatus5 = new TripWithWorkingStatus( instance.getTrip(5), true);
        TripWithWorkingStatus tripWithWorkingStatus14 = new TripWithWorkingStatus( instance.getTrip(14), true);
        TripWithWorkingStatus tripWithWorkingStatus15= new TripWithWorkingStatus( instance.getTrip(15), true);
        TripWithWorkingStatus tripWithWorkingStatus18 = new TripWithWorkingStatus( instance.getTrip(18), true);
        TripWithWorkingStatus tripWithWorkingStatus19= new TripWithWorkingStatus( instance.getTrip(19), true);

        int idOfDepot=1;
        int indexOfStartingDepot=21;
        int indexOfEndingDepot=23;
        int nbDriverSchedules=1;


        DriverSchedule driverSchedule =new DriverSchedule(instance);
        driverSchedule.setIdOfDepot(idOfDepot);
        driverSchedule.setIndexDepotAsStartingPoint(indexOfStartingDepot);
        driverSchedule.setIndexDepotAsEndingPoint(indexOfEndingDepot);
        driverSchedule.setNbDriverSchedules(nbDriverSchedules);
        driverSchedule.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus0);
        driverSchedule.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus8);
        driverSchedule.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus9);
        driverSchedule.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus5);
        driverSchedule.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus14);
        driverSchedule.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus15);
        driverSchedule.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus18);
        driverSchedule.addTripWithWorkingStatusInSchedule(tripWithWorkingStatus19);

       // System.out.println("driver schedule check:"+driverSchedule.getCostC());

    }
}
