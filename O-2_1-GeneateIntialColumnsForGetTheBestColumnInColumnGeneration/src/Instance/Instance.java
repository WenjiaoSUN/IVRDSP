package Instance;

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

    private TripWithWorkingStatus[] tripWithDriveInfos;

    private City[] cities;

    private Depot[] depots;

    private double[][] idleTimeCostForVehicle;
    private double[][] idleTimeCostForDriver;

    private double[][] connectionTime;

    // here for the vehicle we add the changeover cost
    private double[][] changeOverCostForDriver;


//
//    /**
//     *here is the special set, they cover all vehicle short connection for the combined part; either belong to H set or belong to R set
//     */
//    private ArrayList<Arc> arcsSetH;
//    private ArrayList<Arc> arcsSetR;

    public Instance(String nameOfInstance, int nbCities, int nbDepot, int nbVehicleAvailable, int nbDriverAvailable, int nbTrips,
                    double minPlanTurnTime, double shortConnectionTimeForDriver,
                    double shortConnectionTimeForVehicle, double maxDrivingTime,
                    double maxWorkingTime, double fixedCostForDriver, double fixedCostForVehicle,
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
        this.tripWithDriveInfos =new TripWithWorkingStatus[nbTrips];
        this.depots=new Depot[nbDepot];
        this.cities= new City[nbCities];
        this.idleTimeCostForVehicle = new double[nbTrips][nbTrips];
        this.idleTimeCostForDriver = new double[nbTrips][nbTrips];
        this.connectionTime = new double[nbTrips][nbTrips];
        this.changeOverCostForDriver = new double[nbTrips][nbTrips];
        this.maxPercentageOfCombinedTrip=maxPercentageOfCombinedTrip;
        this.maxPlanTime = maxPlanTime;
        for (int i = 0; i < nbTrips; i++) {
            for (int j = 0; j < nbTrips; j++) {
                this.idleTimeCostForVehicle[i][j] = Double.MAX_VALUE;
                this.idleTimeCostForDriver[i][j] = Double.MAX_VALUE;
                this.connectionTime[i][j] = Double.MAX_VALUE;
                //here we add changeover cost for the driver
                this.changeOverCostForDriver[i][j] = Double.MAX_VALUE;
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
                if(this.getConnectionTime(i,j)<Double.MAX_VALUE){
                    nbArcs=nbArcs+1;
                }
            }
        }

        return nbArcs;
    }

    public double getMaxPercentageOfCombinedTrip(){return this.maxPercentageOfCombinedTrip;}


    public Depot getDepot(int i){return this.depots[i];}
    public Depot[] getDepots(){return depots;}
    public City getCity(int i){return  this.cities[i];}
    public City[] getCities(){return cities;}

    public void setCity (int i, City city){this.cities[i]=city;}


    public void setDepot(int i, Depot depot){this.depots[i]= depot;}

    public void setVehicle(int i, Vehicle vehicle) {
        this.vehicles[i] = vehicle;
    }

    public Vehicle getVehicle(int i) {
        return this.vehicles[i];
    }

    public Vehicle[] getVehicles() {
        return vehicles;
    }

    public int getNbVehicleAvailable() {
        return nbVehicleAvailable;
    }

    public int getNbDriverAvailable() {
        return nbDriverAvailable;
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

    /*  public void setExtendTrip(int i, Trip trip){
            this.tripWithDriveInfos[i]=trip;
        }*/
    public TripWithWorkingStatus getExtendTrip (int i){return  this.tripWithDriveInfos[i];}

    public double getFixedCostForDriver() {
        return fixedCostForDriver;
    }

    public double getFixedCostForVehicle() {
        return fixedCostForVehicle;
    }

    public double getConnectionTime(int idOfFirstLeg, int idOfSecondLeg) {
        if ((this.trips[idOfFirstLeg].getIdOfEndCity()==(this.trips[idOfSecondLeg].getIdOfStartCity()))
                &&this.trips[idOfSecondLeg].getDepartureTime() - this.trips[idOfFirstLeg].getArrivalTime()
                >=this.minPlanTurnTime&&this.trips[idOfSecondLeg].getDepartureTime() - this.trips[idOfFirstLeg].getArrivalTime()
                <=this.maxPlanTime)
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
        return this.changeOverCostForDriver[idOfFirstLeg][idOfSecondLeg];
    }

    public void setCostForChangeOver(int idOfFirstLeg, int idOfSecondLeg, double costForChangeOver){
        this.changeOverCostForDriver[idOfFirstLeg][idOfSecondLeg]=costForChangeOver;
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

    public boolean whetherDriverCanStartWithTrip( int idOfTrip) {
        boolean whetherDriverCanStartWithTrip = false;
        for(int k =0; k<nbDepot; k++){
            Depot depot = this.getDepot(k);
            Trip trip = this.getTrip(idOfTrip);
            if (trip.getIdOfStartCity()==depot.getIdOfCityAsDepot()) {
                whetherDriverCanStartWithTrip = true;
            }

        }
        return whetherDriverCanStartWithTrip;
    }

    public boolean whetherDriverCanEndAtTrip( int idOfTrip) {
        boolean whetherDriverCanEndAtTrip = false;

        Trip trip = this.getTrip(idOfTrip);
        for(int k=0;k<nbDepot; k++){
            Depot depot = this.getDepot(k);
            if (trip.getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                whetherDriverCanEndAtTrip = true;
            }

        }
        return whetherDriverCanEndAtTrip;
    }

    public int getNbNodesInShortConnectionOut(){
        int number=0;
        for(int i=0;i<nbTrips;i++){
            for (int j=0;j<nbTrips;j++){
                if(this.getConnectionTime(i,j)==this.shortConnectionTimeForDriver){
                    number=number+1;
                    break;
                }
            }
        }
        return number;
    }

    public int getNbNodesInShortConnectionIn(){
        int number=0;
        for(int i=0;i<nbTrips;i++){
            for(int j=0;j<nbTrips;j++){
                if(this.getConnectionTime(j,i)==this.shortConnectionTimeForDriver){
                    number=number+1;
                    break;
                }
            }
        }
        return number;
    }

    public int getNbPairOfShortConnection(){
        int number=0;
        for(int i=0;i<nbTrips;i++){
            for(int j=0;j<nbTrips;j++){
                if(this.getConnectionTime(i,j)==this.shortConnectionTimeForDriver){
                    number=number+1;
                }
            }
        }
        return number;
    }


    @Override
    public String toString() {
        String s = "Instance{" + "\n"+"\t"+ "instanceName: "+nameOfInstance+
                "\n"+"\t"+"nbCity:"+nbCities +"\t"+"nbDepot:" + nbDepot + "\t" + "maxNbVehicle:" + nbVehicleAvailable + "\t" + "maxNbDriver:" + nbDriverAvailable + "\t" + "nbTrip:" + nbTrips
                + "\n \t" + "minPlanTurnTime:" + minPlanTurnTime + "\t" + "shortConnectionTimeForDriver:" + shortConnectionTimeForDriver + "\t" + "shortConnectionTimeForVehicle:" + shortConnectionTimeForVehicle
                + "\n \t" +"maxDrivingTime:" + maxDrivingTime + "\t" +"maxWorkingTime:" + maxWorkingTime +  "\t" +"maxPercentageOfCombinedTrip:" + maxPercentageOfCombinedTrip+ "\t" +"maxWaitingTime:" + maxPlanTime;
//                + "\t" + "minWorkingTime: " + minWorkingTime + "\t"+ "maxWorkingTime: " + maxWorkingTime;
//
      /*  for(City city: this.cities){
            s+="\n\t" +city;
        }

        for(Depot depot: this.depots) {
            s+="\n\t"+depot;
        }

        for (Vehicle vehicle : this.vehicles) {
            s += "\n\t" + vehicle;
        }
        for (Driver driver : this.drivers) {
            s += "\n\t" + driver;
        }

        for (Trip trip : this.trips) {
            s += "\n\t" + trip;
        }

        s += "\n" + "Cost for the Aircraft:";
        for (double[] costForAircraft : this.idleTimeCostForVehicle) {
            s += "\n\t" + Arrays.toString(costForAircraft);
        }
        s += "\n" + "Cost for the Driver:";
        for (double[] costForCrew : this.idleTimeCostForDriver) {
            s += "\n\t" + Arrays.toString(costForCrew);
        }

        s += "\n" + "Cost for the ChangeOver:";
        for (double[] costForChangeOver: this.changeOverCostForDriver){
            s+= "\n\t"+Arrays.toString(costForChangeOver);
        }*/

//        for (Arc arcInH: this.arcsSetH){
//            s += "\n\t" + "H set:" + arcInH ;
//        }
//
//        for (Arc arcInR: this.arcsSetR){
//            s += "\n\t" + "R set:" + arcInR ;
//        }

        //s+=this.arcsSetH.size();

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
        //System.out.println(instance.getIdleTimeCostForDriver(88,89));

        //InstanceReader reader = new InstanceReader("vehicleLargerExample.txt");
        //InstanceReader reader = new InstanceReader("vehicleRoutingSmallExample.txt");//假如换新文件了，记得下面需要给出人的路径也要修改，每个例子中的人数又不一样
        //Instance instance = reader.readFile(); //这个语句将文本的内容就读出来了
        //System.out.println(instance.getDepot(0));
        //Instance instance = new Instance(6,2, 2, 2, 7,0.75,1,0.9, 7, 8,10,5);
//        Vehicle f1 = new Vehicle(0, "A", "B", 7,9,7);
//        Vehicle f2 = new Vehicle(1, "B", "A", 8, 10,7);
//        Driver c1 = new Driver(0, "A", "A", 11, 13,7);
//        Driver c2 = new Driver(1, "B", "B", 12, 14,7);
//        Trip l0 = new Trip(0, "B", "C", 10.15, 11.15,1);
//        Trip l1 = new Trip(1, "C", "E", 13.00, 13.30,1);
//        Trip l2 = new Trip(2, "E", "A", 16.00, 18.15,1);
//        Trip l3 = new Trip(3, "E", "B", 16.15, 17.30,1);
//        Trip l4 = new Trip(4, "D", "E", 14.45, 15.15,1);
//        Trip l5 = new Trip(5, "C", "D", 12.15, 14.00,1);
//        Trip l6 = new Trip(6, "A", "C", 9.45, 10.45,1);
//        instance.setCrew(0, c1);
//        instance.setCrew(1, c2);
//        instance.setAircraft(0, f1);
//        instance.setAircraft(1, f2);
//        instance.setLeg(0, l0);
//        instance.setLeg(1, l1);
//        instance.setLeg(2, l2);
//        instance.setLeg(3, l3);
//        instance.setLeg(4, l4);
//        instance.setLeg(5, l5);
//        instance.setLeg(6, l6);
//        instance.setCostForAircraft(0, 3, 5);
//        instance.setCostForCrew(0, 3, 7);
//        //add feasible path for the crew
//        PathForDriver pathForCrew0 = new PathForDriver(instance, 0);
//        pathForCrew0.addLeg(l6);
//        pathForCrew0.addLeg(l1);
//        pathForCrew0.addLeg(l2);
//        System.out.println(pathForCrew0);
//
//        PathForDriver pathForCrew00 = new PathForDriver(instance, 0);
//        pathForCrew00.addLeg(l6);
//        pathForCrew00.addLeg(l5);
//        pathForCrew00.addLeg(l4);
//        pathForCrew00.addLeg(l2);
//        System.out.println(pathForCrew00);
//
//        PathForDriver pathForCrew11 = new PathForDriver(instance, 1);
//        pathForCrew11.addLeg(l0);
//        pathForCrew11.addLeg(l1);
//        pathForCrew11.addLeg(l3);
//        System.out.println(pathForCrew11);
//
//        instance.addPathForCrew(pathForCrew0);
//        instance.addPathForCrew(pathForCrew00);
//        instance.addPathForCrew(pathForCrew11);
//        System.out.println("infinity? " + instance.getConnectionTime(2,6));
//        //  System.out.println(ep);
//        //  System.out.println(ep.getPathsForCrew());
//        //  System.out.println(instance.computeMaxNbFeasiblePath());
//
    }


}

