package Solution;

import java.util.ArrayList;

import Instance.*;

public class DriverSchedule {
    private Instance instance;
    private int idOfDriver;
    private int idOfDepot;
    private int indexDepotAsStartingPoint;
    private int indexDepotAsEndingPoint;
    private ArrayList<TripWithWorkingStatus> schedule;

    public DriverSchedule(Instance instance, int idOfDriver) {
        this.instance = instance;
        this.idOfDriver = idOfDriver;
        this.idOfDepot = Integer.MAX_VALUE;
        this.indexDepotAsStartingPoint = Integer.MAX_VALUE;
        this.indexDepotAsEndingPoint = Integer.MAX_VALUE;
        this.schedule = new ArrayList<TripWithWorkingStatus>();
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

    public int getIdOfDriver() {
        return idOfDriver;
    }

    public void setIdOfDriver(int idOfDriver) {
        this.idOfDriver = idOfDriver;
    }


    public ArrayList<TripWithWorkingStatus> getSchedule() {
        return schedule;
    }

    public void addTripWithWorkingStatusInSchedule(TripWithWorkingStatus tripWithWorkingStatus) {
        this.schedule.add(tripWithWorkingStatus);
    }

    public double getIdleTimeCostOfDriverPath() {
        double idleTimeCost = 0;
        for (int i = 0; i < this.schedule.size() - 1; i++) {
            int idOfFormerTrip = this.schedule.get(i).getIdOfTrip();
            int idOfLatterTrip = this.schedule.get(i + 1).getIdOfTrip();
            if (this.instance.getIdleTimeCostForDriver(idOfFormerTrip, idOfLatterTrip) <Double.MAX_VALUE) {
                idleTimeCost = idleTimeCost + this.instance.getIdleTimeCostForDriver(idOfFormerTrip, idOfLatterTrip);
                idleTimeCost= Math.round(100.0*idleTimeCost) / 100.0;
            } else {
                System.out.println("ERROR !!! The method of getIdleTimeCostForDriver");
                System.out.println("idOfFormerTrip = " + idOfFormerTrip);
                System.out.println("idOfLatterTrip = " + idOfLatterTrip);
            }
        }
        return idleTimeCost;
    }

    public boolean whetherPresentTrip(Trip trip){
        boolean whetherPresentTrip=false;
        for(int t=0;t<this.schedule.size();t++){
            TripWithWorkingStatus tripWithWorkingStatus = this.getSchedule().get(t);
           int idTripInSchedule=tripWithWorkingStatus.getIdOfTrip();

           if(trip.getIdOfTrip()==idTripInSchedule){
               whetherPresentTrip=true;
           }
        }
        return whetherPresentTrip;
    }

    public boolean whetherDriverDrivingTrip(Trip trip){
        boolean whetherDriving=false;
        if(this.whetherPresentTrip(trip)) {
            for (int t = 0; t < this.schedule.size(); t++) {
                TripWithWorkingStatus tripWithWorkingStatus = this.getSchedule().get(t);
                int idTripInSchedule = tripWithWorkingStatus.getIdOfTrip();
                if (trip.getIdOfTrip() == idTripInSchedule && tripWithWorkingStatus.getWhetherDriving() == true) {
                    whetherDriving = true;
                }
            }
        }
        return whetherDriving;
    }

    @Override
    public String toString() {
        String s=idOfDriver + " " +schedule.size()+" "+ idOfDepot + " ";
        for(int t=0;t<schedule.size();t++){
            s+=schedule.get(t).getIdOfTrip()+" "+schedule.get(t).getWhetherDriving()+" ";
        }
        return s;
    }

}
