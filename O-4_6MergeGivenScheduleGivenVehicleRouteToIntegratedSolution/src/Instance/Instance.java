package Instance;

import Solution.TripWithDriveInfos;

import java.util.ArrayList;

public class Instance {

    private String nameOfInstance;
    private int nbCities;
    private int nbDepot;
    private int nbVehicleAvailable;
    private int nbDriverAvailable;
    private int nbTrips;
    private int minPlanTurnTime;
    private int shortConnectionTimeForDriver;
    private int shortConnectionTimeForVehicle;
    private int maxDrivingTime;
    private int maxWorkingTime;

    private int fixedCostForDriver;

    private int fixedCostForVehicle;

    private double maxPercentageOfCombinedTrip;

    private int maxPlanTime;
    private Vehicle[] vehicles;
    private Driver[] drivers;
    private Trip[] trips;

    private TripWithDriveInfos[] tripWithDriveInfos;

    private City[] cities;

    private Depot[] depots;

    private int[][] idleTimeCostForVehicle;
    private int[][] idleTimeCostForDriver;

    private int[][] connectionTime;

    // here for the vehicle we add the changeover cost
    private int changeOverCostForDriverPerChange;


//
//    /**
//     *here is the special set, they cover all vehicle short connection for the combined part; either belong to H set or belong to R set
//     */
//    private ArrayList<Arc> arcsSetH;
//    private ArrayList<Arc> arcsSetR;

    public Instance(String nameOfInstance, int nbCities, int nbDepot, int nbVehicleAvailable, int nbDriverAvailable, int nbTrips,
                    int minPlanTurnTime, int shortConnectionTimeForDriver,
                    int shortConnectionTimeForVehicle, int maxDrivingTime,
                    int maxWorkingTime, int fixedCostForDriver, int fixedCostForVehicle, int changeOverCostForDriverPerChange,
                    double maxPercentageOfCombinedTrip, int maxPlanTime) {
        this.nameOfInstance = nameOfInstance;
        this.nbCities = nbCities;
        this.nbDepot = nbDepot;
        this.nbVehicleAvailable = nbVehicleAvailable;
        this.nbDriverAvailable = nbDriverAvailable;
        this.nbTrips = nbTrips;
        this.minPlanTurnTime = minPlanTurnTime;
        this.shortConnectionTimeForDriver = shortConnectionTimeForDriver;
        this.shortConnectionTimeForVehicle = shortConnectionTimeForVehicle;
        this.maxDrivingTime = maxDrivingTime;
        this.maxWorkingTime = maxWorkingTime;
        this.fixedCostForDriver = fixedCostForDriver;
        this.fixedCostForVehicle = fixedCostForVehicle;
        this.vehicles = new Vehicle[nbVehicleAvailable];
        this.drivers = new Driver[nbDriverAvailable];
        this.trips = new Trip[nbTrips];
        this.tripWithDriveInfos = new TripWithDriveInfos[nbTrips];
        this.depots = new Depot[nbDepot];
        this.cities = new City[nbCities];
        this.idleTimeCostForVehicle = new int[nbTrips][nbTrips];
        this.idleTimeCostForDriver = new int[nbTrips][nbTrips];
        this.connectionTime = new int[nbTrips][nbTrips];
        this.changeOverCostForDriverPerChange = changeOverCostForDriverPerChange;
        this.maxPercentageOfCombinedTrip = maxPercentageOfCombinedTrip;
        this.maxPlanTime = maxPlanTime;
        for (int i = 0; i < nbTrips; i++) {
            for (int j = 0; j < nbTrips; j++) {
                this.idleTimeCostForVehicle[i][j] = Integer.MAX_VALUE;
                this.idleTimeCostForDriver[i][j] = Integer.MAX_VALUE;
                this.connectionTime[i][j] = Integer.MAX_VALUE;

            }
        }
//        this.arcsSetH = new ArrayList<>();
//        this.arcsSetR= new ArrayList<>();
    }

    //the basic instance information

    public String getNameOfInstance() {
        return nameOfInstance;
    }

    public void setNameOfInstance(String nameOfInstance) {
        this.nameOfInstance = nameOfInstance;
    }

    public int getNbCities() {
        return nbCities;
    }

    public int getMaxNbVehicleAvailable() {
        return this.nbVehicleAvailable;
    }

    public int getMaxNbDriverAvailable() {
        return this.nbDriverAvailable;
    }

    public int getNbTrips() {
        return this.nbTrips;
    }

    public int getNbDepots() {
        return this.nbDepot;
    }

    public int getNbNodes() {
        return 2 + 2 * nbDepot + nbTrips;
    }

    public int getNbArcs() {
        int nbArcs = 2 * nbDepot;//this is the part1:  count source and sink to depots arcs
        for (int i = 0; i < nbTrips; i++) {
            Trip trip = this.trips[i];
            for (int d = 0; d < nbDepot; d++) {
                //this is the part2:  count the trips to depots arcs
                Depot depot = this.depots[d];
                if (trip.getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                    nbArcs = nbArcs + 1;
                }
                if (trip.getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                    nbArcs = nbArcs + 1;
                }
            }

            for (int j = 0; j < nbTrips; j++) {
                //this is the part3:  count the arcs between trips
                if (this.getConnectionTime(i, j) <= this.maxPlanTime) {
                    nbArcs = nbArcs + 1;
                }
            }
        }

        return nbArcs;
    }

    public double getMaxPercentageOfCombinedTrip() {
        return this.maxPercentageOfCombinedTrip;
    }


    public Depot getDepot(int i) {
        return this.depots[i];
    }

    public Depot[] getDepots() {
        return depots;
    }

    public City getCity(int i) {
        return this.cities[i];
    }

    public City[] getCities() {
        return cities;
    }

    public void setCity(int i, City city) {
        this.cities[i] = city;
    }


    public void setDepot(int i, Depot depot) {
        this.depots[i] = depot;
    }

    //some information about aircrafts

    public void setVehicle(int i, Vehicle vehicle) {
        this.vehicles[i] = vehicle;
    }

    public Vehicle getVehicle(int i) {
        return this.vehicles[i];
    }

    public Vehicle[] getVehicles() {
        return vehicles;
    }

    public double getIdleTimeCostForVehicle(int idOfFirstTrip, int idOfSecondTrip) {
        return this.idleTimeCostForVehicle[idOfFirstTrip][idOfSecondTrip];
    }

    public void setIdleTimeCostForVehicle(int idOfFirstTrip, int idOfSecondTrip, int idleTimeCostForVehicle) {
        this.idleTimeCostForVehicle[idOfFirstTrip][idOfSecondTrip] = idleTimeCostForVehicle;
    }

    //some information about crews
    public void setDriver(int i, Driver driver) {
        this.drivers[i] = driver;
    }

    public Driver getDriver(int i) {
        return this.drivers[i];
    }

    public Driver[] getDrivers() {
        return drivers;
    }

    public double getMaxPlanTime() {
        return maxPlanTime;
    }

    public void setIdleTimeCostForDriver(int idOfFirstTrip, int idOfSecondTrip, int idleTimeCostForDriver) {
        this.idleTimeCostForDriver[idOfFirstTrip][idOfSecondTrip] = idleTimeCostForDriver;
    }

    public double getIdleTimeCostForDriver(int idOfFirstTrip, int idOfSecondTrip) {
        return this.idleTimeCostForDriver[idOfFirstTrip][idOfSecondTrip];
    }


    // some information about trips
    public void setTrip(int i, Trip trip) {
        this.trips[i] = trip;
    }

    public Trip getTrip(int i) {
        return this.trips[i];
    }

    public Trip[] getTrips() {
        return trips;
    }

    /*  public void setExtendTrip(int i, Trip trip){
            this.tripWithDriveInfos[i]=trip;
        }*/
    public TripWithDriveInfos getExtendTrip(int i) {
        return this.tripWithDriveInfos[i];
    }

    public int getFixedCostForDriver() {
        return fixedCostForDriver;
    }

    public int getFixedCostForVehicle() {
        return fixedCostForVehicle;
    }

    public int getConnectionTime(int idOfFirstLeg, int idOfSecondLeg) {
        if ((this.trips[idOfFirstLeg].getIdOfEndCity() == (this.trips[idOfSecondLeg].getIdOfStartCity()))
                && this.trips[idOfSecondLeg].getDepartureTime() - this.trips[idOfFirstLeg].getArrivalTime()
                >= this.minPlanTurnTime
                && this.trips[idOfSecondLeg].getDepartureTime() - this.trips[idOfFirstLeg].getArrivalTime()
                <= this.maxPlanTime)
            return this.trips[idOfSecondLeg].getDepartureTime() - this.trips[idOfFirstLeg].getArrivalTime();
        else
            return Integer.MAX_VALUE;
    }

    public int getShortConnectionTimeForDriver() {
        return shortConnectionTimeForDriver;
    }

    public int getShortConnectionTimeForVehicle() {
        return shortConnectionTimeForVehicle;
    }


    //here we give some information for the ChangeOver
    //here is we want to get the cost of ChangeOver
    public int getCostForChangeOver(int idOfFirstLeg, int idOfSecondLeg) {
        return this.changeOverCostForDriverPerChange;
    }


    public int getMaxDrivingTime() {
        return maxDrivingTime;
    }

    public int getMaxWorkingTime() {
        return maxWorkingTime;
    }

    public boolean whetherVehicleCanStartWithTrip( int idOfTrip) {
        // here we change make the vehicle can start from any depot, so as long as the trip start from a depot city
        // then the vehicle can start with that trip
        boolean whetherVehicleCanStartWithTrip = false;
        Trip trip = this.getTrip(idOfTrip);
        for (int k = 0; k < nbDepot; k++) {
            Depot depot = this.getDepot(k);
            if (trip.getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                whetherVehicleCanStartWithTrip = true;
            }

        }
        return whetherVehicleCanStartWithTrip;
    }

    public boolean whetherVehicleCanEndAtTrip(int idOfTrip) {
        boolean whetherVehicleCanEndAtTrip = false;
        Trip trip = this.getTrip(idOfTrip);
        for (int k = 0; k < nbDepot; k++) {
            Depot depot = this.getDepot(k);
            if (trip.getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                whetherVehicleCanEndAtTrip = true;
            }
        }
        return whetherVehicleCanEndAtTrip;
    }

    public boolean whetherDriverCanStartWithTrip(int idOfDriver, int idOfTrip) {
        boolean whetherDriverCanStartWithTrip = false;
        Driver driver = this.getDriver(idOfDriver);
        for (int k = 0; k < nbDepot; k++) {
            Depot depot = this.getDepot(k);
            Trip trip = this.getTrip(idOfTrip);
            if (trip.getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                whetherDriverCanStartWithTrip = true;
            }

        }
        return whetherDriverCanStartWithTrip;
    }

    public boolean whetherDriverCanEndAtTrip(int idOfDriver, int idOfTrip) {
        boolean whetherDriverCanEndAtTrip = false;
        Driver driver = this.getDriver(idOfDriver);
        Trip trip = this.getTrip(idOfTrip);
        for (int k = 0; k < nbDepot; k++) {
            Depot depot = this.getDepot(k);
            if (trip.getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                whetherDriverCanEndAtTrip = true;
            }

        }
        return whetherDriverCanEndAtTrip;
    }

    public int getDuration(int idOfCity1, int idOfCity2) {
        //Here use distance between the cities stands for the duration of the trip
        int x1 = this.cities[idOfCity1].getCoordinate().getX();
        int x2 = this.cities[idOfCity2].getCoordinate().getX();
        int y1 = this.cities[idOfCity1].getCoordinate().getY();
        int y2 = this.cities[idOfCity2].getCoordinate().getY();
        int duration = (int) (Math.sqrt(Math.pow((x1 - x2), 2) + Math.pow((y1 - y2), 2)));
        return duration;
    }

    public int getConnectionTimeAfterClearNonValidArc(int i, int j) {
        // This is only suitable for us because the vehicle route is based on the driver schedule
        // for any two trip which could never allow driver go back home, then the connection time even not infinitive
        // now the connection time become infinitive
        //through this  way to make the graph be more tight
        int connectionTimeAfterClean = Integer.MAX_VALUE;
        Trip tripI = this.getTrip(i);

        int idCityOfStartI = tripI.getIdOfStartCity();
        int idCityOfEndI = tripI.getIdOfEndCity();

        int durationI = this.getDuration(idCityOfStartI, idCityOfEndI);

        Trip tripJ = this.getTrip(j);
        int idCityOfStartJ = tripJ.getIdOfStartCity();
        int idCityOfEndJ = tripJ.getIdOfEndCity();
        int durationJ = this.getDuration(idCityOfStartJ, idCityOfEndJ);

        int conTimeIANDJ = this.getConnectionTime(i, j);
        int flagOfFailComBackDepot = 0;
        for (int d = 0; d < this.depots.length; d++) {
            Depot depot = this.getDepot(d);
            int idCityAsDepot = depot.getIdOfCityAsDepot();
            int conTimeDepotAndStartCityI = this.getDuration(idCityAsDepot, idCityOfStartI);
            int conTimeEndCityJAndDepot = this.getDuration(idCityOfEndJ, idCityAsDepot);

            if (idCityOfStartI != idCityAsDepot && idCityOfEndJ != idCityAsDepot) {
                if (conTimeDepotAndStartCityI + durationI + conTimeIANDJ + durationJ + conTimeEndCityJAndDepot + 2 * minPlanTurnTime > this.getMaxPlanTime()) {
                    flagOfFailComBackDepot++;
                }
            } else if (idCityOfStartI == idCityAsDepot && idCityOfEndJ == idCityAsDepot) {
                if (conTimeDepotAndStartCityI + durationI + conTimeIANDJ + durationJ + conTimeEndCityJAndDepot > this.getMaxPlanTime()) {
                    flagOfFailComBackDepot++;
                }

            } else {
                if (conTimeDepotAndStartCityI + durationI + conTimeIANDJ + durationJ + conTimeEndCityJAndDepot + minPlanTurnTime > this.getMaxPlanTime()) {
                    flagOfFailComBackDepot++;
                }

            }
        }
        if (flagOfFailComBackDepot == this.depots.length) {
            connectionTimeAfterClean = Integer.MAX_VALUE;
        } else {
            connectionTimeAfterClean = this.getConnectionTime(i, j);
        }
        return connectionTimeAfterClean;
    }

    public int getIdOfCostLestNeighborOutTrip(int idTrip) {
        int idOfCostLestNeighborOutTrip = Integer.MAX_VALUE;
        ArrayList<Trip> tripNeighborArrayList = new ArrayList<>();
        for (int i = 0; i < this.nbTrips; i++) {
            Trip tripFollower = this.getTrip(i);
            int idTripFollower = tripFollower.getIdOfTrip();
            if (this.getConnectionTimeAfterClearNonValidArc(idTrip, idTripFollower) <= this.maxPlanTime) {
                tripNeighborArrayList.add(tripFollower);
            }
        }
        if (tripNeighborArrayList != null) {
            int minCost = Integer.MAX_VALUE;
            for (int i = 0; i < tripNeighborArrayList.size(); i++) {
                Trip tripFollower = tripNeighborArrayList.get(i);
                int idFollower = tripFollower.getIdOfTrip();
                double costIdToFollower = this.getIdleTimeCostForVehicle(idTrip, idFollower);
                if (costIdToFollower <= minCost) {
                    idOfCostLestNeighborOutTrip = idFollower;
                }
            }
        }
        return idOfCostLestNeighborOutTrip;

    }


    public boolean whetherTwoTripConflict(Trip trip1, Trip trip2) {
        int minPlanTime = 15;

        boolean whetherTwoTripConflict = false;
        int depTime1 = trip1.getDepartureTime();
        int arrTime1 = trip1.getArrivalTime();
        int depTime2 = trip2.getDepartureTime();
        int arrTime2 = trip2.getArrivalTime();

        int depTime1_extend = depTime1 - minPlanTime;
        int arrTime1_extend = arrTime1 + minPlanTime;

        if (trip1.getIdOfTrip() != trip2.getIdOfTrip() &&
                ((depTime2 > depTime1_extend && depTime2 < arrTime1_extend)
                        ||
                        (arrTime2 > depTime1_extend && arrTime2 < arrTime1_extend))

        ) {
            whetherTwoTripConflict = true;
        }

        // above is take the extended range 1 as reference, now tak the 2

        int depTime2_extend = depTime2 - minPlanTime;
        int arrTime2_extend = arrTime2 + minPlanTime;

        if (trip1.getIdOfTrip() != trip2.getIdOfTrip() &&
                ((depTime1 > depTime2_extend && depTime1 < arrTime2_extend)
                        ||
                        (arrTime1 > depTime2_extend && arrTime1 < arrTime2_extend))

        ) {
            whetherTwoTripConflict = true;
        }

        return whetherTwoTripConflict;
    }


    public int getNbConflictTripToThis(Trip currentTrip) {
        int nbConflictTripToThis = 0;
        for (int t = 0; t < this.nbTrips; t++) {
            Trip trip = this.getTrip(t);
            boolean weatherConflict = this.whetherTwoTripConflict(currentTrip, trip);
            if (weatherConflict) {
                nbConflictTripToThis++;
            }
        }
        return nbConflictTripToThis;
    }

    public ArrayList<Trip> getConflictTrips(Trip currentTrip) {
        ArrayList<Trip> conflictTrips = new ArrayList<>();
        for (int t = 0; t < this.nbTrips; t++) {
            Trip trip = this.getTrip(t);
            boolean weatherConflict = this.whetherTwoTripConflict(currentTrip, trip);
            if (weatherConflict) {
                conflictTrips.add(trip);
            }
        }
        return conflictTrips;
    }

    public int getMaxNbConflictTrip() {
        int nbMaxConflict = 1;
        for (int t = 0; t < this.nbTrips; t++) {
            Trip trip = this.getTrip(t);
            if(this.getNbConflictTripToThis(trip)+1>nbMaxConflict){
                nbMaxConflict=this.getNbConflictTripToThis(trip)+1;
            }
        }
        return nbMaxConflict;
    }

    public Trip getTripWithMaxConflict(){
        Trip  tripWithMaxConflict=null;
        for(int t=0;t<this.nbTrips;t++){
            Trip trip=this.getTrip(t);
            ArrayList<Trip> conflictTripsToTrip=this.getConflictTrips(trip);
            int maxNbConflictTrip=this.getMaxNbConflictTrip();
            if ((conflictTripsToTrip.size()+1)==maxNbConflictTrip){
                tripWithMaxConflict=trip;
            }
        }
        return tripWithMaxConflict;
    }


    @Override
    public String toString() {
        String s = "Instance{" + "\n" + "\t" + "instanceName: " + nameOfInstance +
                "\n" + "\t" + "nbCity:" + nbCities + "\t" + "nbDepot:" + nbDepot + "\t" + "maxNbVehicle:" + nbVehicleAvailable + "\t" + "maxNbDriver:" + nbDriverAvailable + "\t" + "nbTrip:" + nbTrips
                + "\n \t" + "minPlanTurnTime:" + minPlanTurnTime + "\t" + "shortConnectionTimeForDriver:" + shortConnectionTimeForDriver + "\t" + "shortConnectionTimeForVehicle:" + shortConnectionTimeForVehicle
                + "\n \t" + "maxDrivingTime:" + maxDrivingTime + "\t" + "maxWorkingTime:" + maxWorkingTime + "\t" + "maxPercentageOfCombinedTrip:" + maxPercentageOfCombinedTrip + "\t" + "maxWaitingTime:" + maxPlanTime;

        return s;

        /**
         * Attention: Here we use Array (not List), for the reader when we want print out something, it will fist get the meme adrress
         * so we need to construct a for loop to modify the toString
         * But List has its own toString, and it will show us things in the same line
         * for the list type, in order easy to read it is also need to use for loop to modify the output
         */
    }

    public static void main(String[] args) {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day3_nbTrips450_combPer0.25.txt");
        Instance instance = reader.readFile();
        System.out.println(instance);
//        System.out.println(instance.getMaxNbConflict());
//        Trip trip0=instance.getTrip(0);
//        System.out.println(instance.getConflictTrips(trip0));
        System.out.println(instance.getTripWithMaxConflict());
        System.out.println("size of getconflict 98 "+instance.getConflictTrips(instance.getTrip(98)).size());
        System.out.println(instance.getConflictTrips(instance.getTrip(98)).size());
        System.out.println(instance.getMaxNbConflictTrip());
//
    }


}
