package InstanceGet;

public class Trip {
    private int idOfTrip;
//    private int idOfShift;
    private int idOfStartCity;
    private int idOfEndCity;
//
//    private double duration;
    private int departureTime;
    private int arrivalTime;
    private int nbCombinedVehicle;
    public Trip(int idOfTrip, int idOfStartCity, int idOfEndCity, int departureTime, int arrivalTime, int nbCombinedVehicle){
        this.idOfTrip=idOfTrip;
//        this.idOfShift =idOfShift;
        this.idOfStartCity = idOfStartCity;
        this.idOfEndCity = idOfEndCity;
//        this.duration=0;
        this.departureTime=departureTime;
        this.arrivalTime=arrivalTime;
        this.nbCombinedVehicle=nbCombinedVehicle;
    }

    public int getIdOfTrip() {
        return idOfTrip;
    }

//    public int getIdOfShift( ){return  idOfShift; }

    public int getIdOfStartCity() {
        return idOfStartCity;
    }

    public int getIdOfEndCity() {
        return idOfEndCity;
    }

    public int getDepartureTime(){
        return departureTime;
    }

    public int getArrivalTime(){
        return arrivalTime;
    }

    public int getNbCombinedVehicle() {
        return nbCombinedVehicle;
    }

    public void setNbCombinedVehicle(int nbCombinedVehicle) {
        this.nbCombinedVehicle = nbCombinedVehicle;
    }

    public void setDepartureTime(int departureTime) {
        this.departureTime =  departureTime;
    }

    public void setArrivalTime(int arrivalTime){
        this.arrivalTime=arrivalTime;
    }


    @Override
    public String toString() {
        return  idOfTrip+" "+idOfStartCity+" "+idOfEndCity
                +" "+ departureTime+" "+arrivalTime+" "+nbCombinedVehicle ;
        //"+ idOfShift +"
    }

    public static void main(String[] args) {
        Trip trip = new Trip(0, 0, 1, 7,8, 1);
        System.out.println(trip);
    }
}
