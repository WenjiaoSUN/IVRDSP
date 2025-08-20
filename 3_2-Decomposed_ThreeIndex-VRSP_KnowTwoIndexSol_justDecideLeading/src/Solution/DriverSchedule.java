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
//    public void addIdTripInSchedule(int idOfTrip){
//        this.schedule.add(idOfTrip);
//    }


    public ArrayList<TripWithWorkingStatus> getSchedule() {
        return schedule;
    }

    public void addTripWithWorkingStatusInSchedule(TripWithWorkingStatus tripWithWorkingStatus) {
        this.schedule.add(tripWithWorkingStatus);
    }


    public boolean whetherDriverOperate(int idOfTrip) {
        Boolean whetherOperate = false;
        for (int i = 0; i < this.schedule.size(); i++) {
            if (this.schedule.get(i).getIdOfTrip() == idOfTrip) {
                whetherOperate = this.schedule.get(i).getWhetherDriving();
            }
        }
        return whetherOperate;
    }

    public boolean whetherTwoTripSuccessive(int firstId, int secondId) {
        Boolean whetherTwoTripSuccessiveExistInSchedule = false;
        for (int i = 0; i < this.schedule.size() - 1; i++) {
            if (this.schedule.get(i).getIdOfTrip() == firstId && this.schedule.get(i + 1).getIdOfTrip() == secondId) {
                whetherTwoTripSuccessiveExistInSchedule = true;
            }
        }
        return whetherTwoTripSuccessiveExistInSchedule;
    }

    public boolean whetherTripPresent(int idOfTrip) {
        boolean whetherTripPresent = false;
        for (int i = 0; i < this.schedule.size(); i++) {
            if (this.schedule.get(i).getIdOfTrip() == idOfTrip) {
                whetherTripPresent = true;
            }
        }
        return whetherTripPresent;
    }

    public boolean whetherHaveAnyShortConnection() {
        boolean whetherTripHaveAnyShortConnection = false;
        for (int t = 0; t < this.schedule.size() - 1; t++) {
            Trip firstTrip = this.schedule.get(t);
            Trip secondTrip = this.schedule.get(t + 1);
            int connectionTime = secondTrip.getDepartureTime() - firstTrip.getArrivalTime();
            if (connectionTime <= this.instance.getShortConnectionTimeForDriver()) {
                whetherTripHaveAnyShortConnection = true;
                //System.out.println("There is a short connection between trip_"+firstTrip.getIdOfTrip()+" and trip_"+secondTrip.getIdOfTrip());
            }

        }
        return whetherTripHaveAnyShortConnection;
    }


    public boolean whetherTripBelongToAShortConnectionInCurrentSchedule(int idOfTrip) {
        boolean whetherTripBelongToShortConnectionInCurrentSchedule = false;
        if (this.whetherTripPresent(idOfTrip)) {
            for (int i = 0; i < this.schedule.size(); i++) {
                int idOfFirstTrip = this.schedule.get(0).getIdOfTrip();
                int idOfLastTrip = this.schedule.get(this.schedule.size() - 1).getIdOfTrip();
                if (idOfFirstTrip == idOfTrip) {
                    // then just check the follow one
                    int idFollowerTripId = this.getSchedule().get(1).getIdOfTrip();
                    if (instance.getConnectionTimeAfterClearNonValidArc(idOfTrip, idFollowerTripId) <= this.instance.getShortConnectionTimeForDriver()) {
                        whetherTripBelongToShortConnectionInCurrentSchedule = true;
//                        System.out.println("shortConnection from trip_" + idOfTrip + "to Trip_" + idFollowerTripId + " connection time"
//                                + instance.getConnectionTimeAfterClearNonValidArc(idOfTrip, idFollowerTripId));
                    }
                } else if (idOfLastTrip == idOfTrip) {
                    // then just check the previous one
                    int idPreviousTripId = this.getSchedule().get(this.schedule.size() - 2).getIdOfTrip();
                    if (instance.getConnectionTimeAfterClearNonValidArc(idPreviousTripId, idOfTrip) <= this.instance.getShortConnectionTimeForDriver()) {
                        whetherTripBelongToShortConnectionInCurrentSchedule = true;
//                        System.out.println("shortConnection from trip_" + idPreviousTripId + " to trip_" + idOfTrip + " connection time"
//                                + instance.getConnectionTimeAfterClearNonValidArc(idPreviousTripId, idOfTrip));
                    }
                } else {
                    // check the previous or following, so as long as two is successive
                    for (int index = 0; index < this.schedule.size(); index++) {
                        if (this.schedule.get(index).getIdOfTrip() == idOfTrip) {
                            int indexOfPreviousTrip = index - 1;
                            int idPreviousTrip = this.schedule.get(indexOfPreviousTrip).getIdOfTrip();
                            int indexOfFollowingTrip = index + 1;
                            int idFollowingTrip = this.schedule.get(indexOfFollowingTrip).getIdOfTrip();
                            if (instance.getConnectionTime(idPreviousTrip, idOfTrip) <= this.instance.getShortConnectionTimeForDriver() ||
                                    instance.getConnectionTime(idOfTrip, idFollowingTrip) <= this.instance.getShortConnectionTimeForDriver()) {
                                whetherTripBelongToShortConnectionInCurrentSchedule = true;
                                if (whetherTripBelongToShortConnectionInCurrentSchedule) {
                                    if (instance.getConnectionTime(idPreviousTrip, idOfTrip) <= this.instance.getShortConnectionTimeForDriver()) {
//                                        System.out.println("shortConnection from the trip_"
//                                                + idPreviousTrip + " to trip_" + idOfTrip + " connection time:"
//                                                + instance.getConnectionTimeAfterClearNonValidArc(idPreviousTrip, idOfTrip));
                                    }else {
//                                        System.out.println(" or shortConnection from the trip_" + idOfTrip + " to trip_"
//                                                + idFollowingTrip + "connection time:"
//                                                + instance.getConnectionTimeAfterClearNonValidArc(idOfTrip, idFollowingTrip));
                                    }
                                }
                            }

                        }
                    }

                }

            }

        }
        return whetherTripBelongToShortConnectionInCurrentSchedule;
    }



    public boolean whetherTripBelongToShortConnectionToACombinedTrip(int idOfTrip) {
        boolean whetherTripBelongToShortConnectionInCurrentScheduleAndConnectedWithCombinedTrip = false;
        if (this.whetherTripPresent(idOfTrip)) {
            for (int i = 0; i < this.schedule.size(); i++) {
                int idOfFirstTrip = this.schedule.get(0).getIdOfTrip();
                int idOfLastTrip = this.schedule.get(this.schedule.size() - 1).getIdOfTrip();
                if (idOfFirstTrip == idOfTrip) {
                    // then just check the follow one
                    int idFollowerTripId = this.getSchedule().get(1).getIdOfTrip();
                    if (instance.getConnectionTimeAfterClearNonValidArc(idOfTrip, idFollowerTripId) <= this.instance.getShortConnectionTimeForDriver()) {
                        if (instance.getTrip(idFollowerTripId).getNbVehicleNeed() > 1.99) {
                            whetherTripBelongToShortConnectionInCurrentScheduleAndConnectedWithCombinedTrip = true;
//                            System.out.println("the trip_"+idOfTrip +" belong to a short connection and to a combine trip_"
//                                    +idFollowerTripId+ "connection time:"
//                                    + instance.getConnectionTimeAfterClearNonValidArc(idOfTrip,idFollowerTripId));
                        }

                    }
                } else if (idOfLastTrip == idOfTrip) {
                    // then just check the previous one
                    int idPreviousTripId = this.getSchedule().get(this.schedule.size() - 2).getIdOfTrip();
                    if (instance.getConnectionTimeAfterClearNonValidArc(idPreviousTripId, idOfTrip) <= this.instance.getShortConnectionTimeForDriver()) {
                        if (instance.getTrip(idOfFirstTrip).getNbVehicleNeed() > 1.99) {
                            whetherTripBelongToShortConnectionInCurrentScheduleAndConnectedWithCombinedTrip = true;
//                            System.out.println("the trip_"+idOfTrip +" belong to a short connection and from a combine trip_"
//                                    +idPreviousTripId+ "connection time:"
//                                    + instance.getConnectionTimeAfterClearNonValidArc(idPreviousTripId,idOfTrip));
                        }
                    }
                } else {
                    // check the previous or following, so as long as two is successive
                    int indexOfTheTrip = Integer.MAX_VALUE;
                    for (int index = 0; index < this.schedule.size(); index++) {
                        if (this.getSchedule().get(index).getIdOfTrip() == idOfTrip) {
                            int indexOfPreviousTrip = index - 1;
                            int idPreviousTrip = this.schedule.get(indexOfPreviousTrip).getIdOfTrip();
                            int indexOfFollowingTrip = index + 1;
                            int idFollowingTrip = this.schedule.get(indexOfFollowingTrip).getIdOfTrip();
                            if (instance.getConnectionTime(idPreviousTrip, idOfTrip) <= this.instance.getShortConnectionTimeForDriver() ||
                                    instance.getConnectionTime(idOfTrip, idFollowingTrip) <= this.instance.getShortConnectionTimeForDriver()) {
                                if (instance.getTrip(idPreviousTrip).getNbVehicleNeed() > 1.99 || instance.getTrip(idFollowingTrip).getNbVehicleNeed() > 1.99) {
                                    whetherTripBelongToShortConnectionInCurrentScheduleAndConnectedWithCombinedTrip = true;
//                                    System.out.println("the trip_"+idOfTrip +" belong to a short connection and from a combine trip_"
//                                            +idPreviousTrip+ "connection time:"
//                                            + instance.getConnectionTimeAfterClearNonValidArc(idPreviousTrip,idOfTrip));
//                                    System.out.println("or the trip_"+idOfTrip +" belong to a short connection and to a combine trip_"
//                                            +idFollowingTrip+ "connection time:"
//                                            + instance.getConnectionTimeAfterClearNonValidArc(idOfTrip,idFollowingTrip));
                                }
                            }

                        }
                    }

                }

            }

        }
        return whetherTripBelongToShortConnectionInCurrentScheduleAndConnectedWithCombinedTrip;
    }

    public int getMaxLengthFixedWhenThereAreShortConnectionsInside() {
        int maxIndexForFixed = this.schedule.size();
        ArrayList<Trip> secondTripInShortConnection = new ArrayList<>();
        for (int i = 0; i < this.schedule.size() - 1; i++) {
            Trip firstTrip = this.schedule.get(i);
            Trip secondTrip = this.schedule.get(i + 1);
            int connectionTime = secondTrip.getDepartureTime() - firstTrip.getArrivalTime();
            if (connectionTime <= this.instance.getShortConnectionTimeForDriver()) {
                // System.out.println("now we add the short connection of second trip is "+ secondTrip);
                secondTripInShortConnection.add(secondTrip);
            }
        }
        //System.out.println("short connection of second trip in the schedule is :"+secondTripInShortConnection);
        //check whether shortConnection is continuous
        if (secondTripInShortConnection.isEmpty()) {
            maxIndexForFixed = this.schedule.size();
        } else {
            if (secondTripInShortConnection.size() == 1) {
                maxIndexForFixed = this.schedule.size();// only one pair of trips have short connection in the driver schedule
                for (int k = 0; k < this.schedule.size(); k++) {
                    Trip trip = this.schedule.get(k);
                    if (trip.getIdOfTrip() == secondTripInShortConnection.get(0).getIdOfTrip()) {
                        maxIndexForFixed = k + 1;
                        break;
                    }
                }
            } else {
                // have more than one pair of trips have short connection in the driver schedule
                for (int j = 0; j < secondTripInShortConnection.size() - 1; j++) {
                    int idF = secondTripInShortConnection.get(j).getIdOfTrip();
                    int idS = secondTripInShortConnection.get(j + 1).getIdOfTrip();
                    boolean whetherContinous = this.whetherTwoTripSuccessive(idF, idS);
                    // find the ending of the continous of trips have short connection in the driver schedule
                    //(when there are more than one pair of short connetion)
//                    if()
                    System.out.println("");
                    if (whetherContinous == false) {
                        for (int t = 0; t < this.schedule.size(); t++) {
                            Trip tripInSchedule = this.schedule.get(t);
                            if (tripInSchedule.getIdOfTrip() == idF) {
                                maxIndexForFixed = t + 1;
                                break;
                            }
                        }

                    }
                }
            }

        }
        return maxIndexForFixed;

    }

    public int getIndexOfIdTrip(int idTrip){
        int index=Integer.MAX_VALUE;
        for(int t=0;t<this.schedule.size();t++){
            if(this.schedule.get(t).getIdOfTrip()==idTrip){
                index=t;
            }
        }
        return index;
    }
    public int getFirstIndexOfPassengerStatus() {
        int firstIndexOfPassengerStatus = this.schedule.size() - 1;
        for (int t = 0; t < this.schedule.size(); t++) {
            boolean whetherDriving = this.schedule.get(t).getWhetherDriving();
            if (whetherDriving == false) {
                firstIndexOfPassengerStatus = t;
                break;
            }
        }

        return firstIndexOfPassengerStatus;
    }


    public int getFirstEndingIndexShortConnection() {
        int firstIndexContinuousShortConnectionEnd = this.getMaxLengthFixedWhenThereAreShortConnectionsInside() - 1;
        return firstIndexContinuousShortConnectionEnd;
    }

    public ArrayList<Integer> getCommonTripsId(DriverSchedule driverSchedule){
        ArrayList<Integer> commonTripsId= new ArrayList<>();
        for(int t=0; t<this.schedule.size();t++){
            TripWithWorkingStatus trip= this.getSchedule().get(t);
            int idTrip=trip.getIdOfTrip();
            for(int i=0;i<driverSchedule.schedule.size();i++){
                int idParaTrip=driverSchedule.getSchedule().get(i).getIdOfTrip();
                if(idParaTrip==idTrip){
                    commonTripsId.add(idTrip);
                }
            }
        }
        return commonTripsId;
    }




    @Override
    public String toString() {
        //idDriver, nbTrips, idStDepot, [idTrips]

        return
                " idDriver=" + idOfDriver + ", idDepot " + idOfDepot + ", indexDepotAsStartingPoint " + indexDepotAsStartingPoint +
                        ", schedule=" + schedule + ", indexDepotAsEndingPoint " + indexDepotAsEndingPoint + "\n";
    }

}
