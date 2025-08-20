package Instance;

//import Solution.TripWithDriveInfos;

public class Instance {

    private String nameOfInstance;
    private int nbCities;
    private int nbDepot;
    private int nbVehicleAvailable;
    private int nbDriverAvailable;
    private int nbTrips;
    private double minPlanTurnTime;
    private double shortConnectionTimeForDriver;
    private double shortConnectionTimeForVehicle;
    private double maxDrivingTime;
    private double maxWorkingTime;

    private double fixedCostForDriver;

    private double fixedCostForVehicle;

    private double maxPercentageOfCombinedTrip;

    private  double maxPlanTime;
    private Vehicle[] vehicles;
    private Driver[] drivers;
    private Trip[] trips;

//    private TripWithDriveInfos[] tripWithDriveInfos;

    private City[] cities;

    private Depot[] depots;

    private double[][] idleTimeCostForVehicle;
    private double[][] idleTimeCostForDriver;

    private double[][] connectionTime;

    // here for the vehicle we add the changeover cost
    private double changeOverCostForDriver;


//
//    /**
//     *here is the special set, they cover all vehicle short connection for the combined part; either belong to H set or belong to R set
//     */
//    private ArrayList<Arc> arcsSetH;
//    private ArrayList<Arc> arcsSetR;

    public Instance(String nameOfInstance, int nbCities, int nbDepot, int nbVehicleAvailable, int nbDriverAvailable, int nbTrips,
                    double minPlanTurnTime, double shortConnectionTimeForDriver,
                    double shortConnectionTimeForVehicle, double maxDrivingTime,
                    double maxWorkingTime, double fixedCostForDriver, double fixedCostForVehicle,double changeOverCostForDriverPerChange,
                    double maxPercentageOfCombinedTrip, double maxPlanTime) {
        this.nameOfInstance=nameOfInstance;
        this.nbCities=nbCities;
        this.nbDepot=nbDepot;
        this.nbVehicleAvailable = nbVehicleAvailable;
        this.nbDriverAvailable = nbDriverAvailable;
        this.nbTrips = nbTrips;
        this.minPlanTurnTime=minPlanTurnTime;
        this.shortConnectionTimeForDriver = shortConnectionTimeForDriver;
        this.shortConnectionTimeForVehicle=shortConnectionTimeForVehicle;
        this.maxDrivingTime=maxDrivingTime;
        this.maxWorkingTime=maxWorkingTime;
        this.fixedCostForDriver = fixedCostForDriver;
        this.fixedCostForVehicle = fixedCostForVehicle;
        this.vehicles = new Vehicle[nbVehicleAvailable];
        this.drivers = new Driver[nbDriverAvailable];
        this.trips = new Trip[nbTrips];
//        this.tripWithDriveInfos =new TripWithDriveInfos[nbTrips];
        this.depots=new Depot[nbDepot];
        this.cities= new City[nbCities];
        this.idleTimeCostForVehicle = new double[nbTrips][nbTrips];
        this.idleTimeCostForDriver = new double[nbTrips][nbTrips];
        this.connectionTime = new double[nbTrips][nbTrips];
        this.changeOverCostForDriver = changeOverCostForDriverPerChange;
        this.maxPercentageOfCombinedTrip=maxPercentageOfCombinedTrip;
        this.maxPlanTime = maxPlanTime;
        for (int i = 0; i < nbTrips; i++) {
            for (int j = 0; j < nbTrips; j++) {
                this.idleTimeCostForVehicle[i][j] = Double.MAX_VALUE;
                this.idleTimeCostForDriver[i][j] = Double.MAX_VALUE;
                this.connectionTime[i][j] = Double.MAX_VALUE;
                //here we add changeover cost for the driver
            }
        }
//        this.arcsSetH = new ArrayList<>();
//        this.arcsSetR= new ArrayList<>();
    }

    //the basic instance information

    public String  getNameOfInstance() {return nameOfInstance;}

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

    public int getNbDepots() { return this.nbDepot; }

    public int getNbNodes(){return 2+2*nbDepot+nbTrips;}

    public int getNbArcs(){
        int nbArcs= 2*nbDepot;//this is the part1:  count source and sink to depots arcs
        for(int i=0;i<nbTrips;i++){
            Trip trip =this.trips[i];
            for(int d=0;d<nbDepot;d++){
                //this is the part2:  count the trips to depots arcs
                Depot depot= this.depots[d];
                if(trip.getIdOfStartCity()==depot.getIdOfCityAsDepot()){
                    nbArcs=nbArcs+1;
                }
                if(trip.getIdOfEndCity()==depot.getIdOfCityAsDepot()){
                    nbArcs=nbArcs+1;
                }
            }

            for (int j=0;j<nbTrips;j++){
                //this is the part3:  count the arcs between trips
                if(this.getConnectionTime(i,j)<=this.maxPlanTime){
                    nbArcs=nbArcs+1;
                }
            }
        }

        return nbArcs;
    }

    public double getMaxPercentageOfCombinedTrip(){return this.maxPercentageOfCombinedTrip;}


    public Depot getDepot(int idOfDepot){
        Depot depot=null;
        for (int p=0;p<nbDepot;p++){
           if(this.depots[p].getIdOfDepot()==idOfDepot){
               depot=this.depots[p];
           }
        }
        if(depot.equals(null)){
            System.out.println("we can not found the depot with id_"+idOfDepot);
        }
        return depot;
    }
    public Depot[] getDepots(){return depots;}
    public City getCity(int i){return  this.cities[i];}
    public City[] getCities(){return cities;}

    public void setCity (int i, City city){this.cities[i]=city;}


    public void setDepot(int i, Depot depot){this.depots[i]= depot;}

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

    public void setIdleTimeCostForVehicle(int idOfFirstTrip, int idOfSecondTrip, double idleTimeCostForVehicle) {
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

    public void setIdleTimeCostForDriver(int idOfFirstTrip, int idOfSecondTrip, double idleTimeCostForDriver) {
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

//    public TripWithDriveInfos getExtendTrip (int i){return  this.tripWithDriveInfos[i];}

    public double getFixedCostForDriver() {
        return fixedCostForDriver;
    }

    public double getFixedCostForVehicle() {
        return fixedCostForVehicle;
    }

    public double getConnectionTime(int idOfFirstLeg, int idOfSecondLeg) {
        if ((this.trips[idOfFirstLeg].getIdOfEndCity()==(this.trips[idOfSecondLeg].getIdOfStartCity()))
                &&this.trips[idOfSecondLeg].getDepartureTime() - this.trips[idOfFirstLeg].getArrivalTime()
                >=this.minPlanTurnTime)
            return this.trips[idOfSecondLeg].getDepartureTime() - this.trips[idOfFirstLeg].getArrivalTime();
        else
            return Double.MAX_VALUE;
    }

    public double getShortConnectionTimeForDriver() {
        return shortConnectionTimeForDriver;
    }

    public double getShortConnectionTimeForVehicle(){ return  shortConnectionTimeForVehicle;}


    //here we give some information for the ChangeOver
    //here is we want to get the cost of ChangeOver
    public double getCostForChangeOver(int idOfFirstLeg, int idOfSecondLeg){
        return this.changeOverCostForDriver;
    }

    public void setCostForChangeOver(int idOfFirstLeg, int idOfSecondLeg, double costForChangeOver){
        this.changeOverCostForDriver=costForChangeOver;
    }

    public double getMaxDrivingTime(){return maxDrivingTime;}

    public double getMaxWorkingTime(){return maxWorkingTime;}

    public boolean whetherVehicleCanStartWithTrip(int idOfVehicle, int idOfTrip) {
        // here we change make the vehicle can start from any depot, so as long as the trip start from a depot city
        // then the vehicle can start with that trip
        boolean whetherVehicleCanStartWithTrip = false;
        Trip trip = this.getTrip(idOfTrip);
        for(int k=0; k<nbDepot;k++){
            Depot depot = this.getDepot(k);
            if (trip.getIdOfStartCity()==depot.getIdOfCityAsDepot()) {
                whetherVehicleCanStartWithTrip = true;
            }

        }
        return whetherVehicleCanStartWithTrip;
    }

    public boolean whetherVehicleCanEndAtTrip(int idOfVehicle, int idOfTrip) {
        boolean whetherVehicleCanEndAtTrip = false;
        Vehicle vehicle = this.getVehicle(idOfVehicle);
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
        for(int k =0; k<nbDepot; k++){
            Depot depot = this.getDepot(k);
            Trip trip = this.getTrip(idOfTrip);
            if (trip.getIdOfStartCity()==depot.getIdOfCityAsDepot()) {
                whetherDriverCanStartWithTrip = true;
            }

        }
        return whetherDriverCanStartWithTrip;
    }

    public boolean whetherDriverCanEndAtTrip(int idOfDriver, int idOfTrip) {
        boolean whetherDriverCanEndAtTrip = false;
        Driver driver = this.getDriver(idOfDriver);
        Trip trip = this.getTrip(idOfTrip);
        for(int k=0;k<nbDepot; k++){
            Depot depot = this.getDepot(k);
            if (trip.getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                whetherDriverCanEndAtTrip = true;
            }

        }
        return whetherDriverCanEndAtTrip;
    }

    public int getNbCombinedTrips(){
        int nbCombinedTrips=0;
        for(int i=0;i<this.trips.length;i++){
            int nbVehicleInTrip=this.trips[i].nbVehicleNeed;
            if(nbVehicleInTrip>1.99){
                nbCombinedTrips++;
            }
        }
        return nbCombinedTrips;
    }

    public double getMinPlanTurnTime(){
        return minPlanTurnTime;
    }

    public Trip getCorrespondingIdTrip(int idTrip){
        Trip trip= null;
        for(int i=0;i<this.nbTrips;i++){
            Trip tripInInstance = this.getTrip(i);
            int idTripInInstance=tripInInstance.getIdOfTrip();
            if(idTrip==idTripInInstance){
                trip=tripInInstance;
            }
        }
        return  trip;
    }



    @Override
    public String toString() {
        String s = "Instance{" + "\n"+"\t"+ "instanceName: "+nameOfInstance+
                "\n"+"\t"+"nbCity:"+nbCities +"\t"+"nbDepot:" + nbDepot + "\t" + "maxNbVehicle:" + nbVehicleAvailable + "\t" + "maxNbDriver:" + nbDriverAvailable + "\t" + "nbTrip:" + nbTrips
                + "\n \t" + "minPlanTurnTime:" + minPlanTurnTime + "\t" + "shortConnectionTimeForDriver:" + shortConnectionTimeForDriver + "\t" + "shortConnectionTimeForVehicle:" + shortConnectionTimeForVehicle
                + "\n \t" +"maxDrivingTime:" + maxDrivingTime + "\t" +"maxWorkingTime:" + maxWorkingTime +  "\t" +"maxPercentageOfCombinedTrip:" + maxPercentageOfCombinedTrip+ "\t" +"maxWaitingTime:" + maxPlanTime;
//        for (int t=0;t<nbTrips;t++){
//            s+="\n"+this.trips[t];
//        }
        return s;

        /**
         * Attention: Here we use Array (not List), for the reader when we want print out something, it will fist get the meme adrress
         * so we need to construct a for loop to modify the toString
         * But List has its own toString, and it will show us things in the same line
         * for the list type, in order easy to read it is also need to use for loop to modify the output
         */
    }

    public static void main(String[] args) {
        InstanceReader reader = new InstanceReader("Instance Generate.txt");
        Instance instance = reader.readFile();
        System.out.println(instance);
    }


}
