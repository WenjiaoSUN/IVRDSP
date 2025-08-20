//package Solution;
//
//import Instance.Instance;
//import Instance.Trip;
//import java.util.ArrayList;
//
///**
// * Here we change the private to protected because of the instance is used
// * Public is for all classes is visible; private is only visible for the current class;
// * protected is between the private and public
// * Attention: it is only used in the case of when it has child class and need use other class
// */
//
//public abstract class PathForResource {
//    protected  Instance instance;
//    protected int id;
//    protected ArrayList<Trip> tripsInPath;
//
//    public PathForResource(Instance instance, int id){
//        this.instance = instance;
//        this.id = id;
//        this.tripsInPath = new ArrayList<>();
//    }
//
//    public void addTrip(Trip trip) {
//        this.tripsInPath.add(trip);
//    }
//
//    public int getId() {
//        return id;
//    }
//
//    /**
//     * ps:In order to check all the trip has been visited in the class solution
//     * we need a method to tell us whether it has been showed in this path
//     */
//
//    public boolean isPresentInPath(Trip trip) {
//        for (int i = 0; i < this.tripsInPath.size(); i++) {
//            if (this.tripsInPath.get(i).equals(trip)) {
//                return true;
//            }
//        }
//        return false;
//    }
//
//
//    public ArrayList<Trip> getTripsInPath() {
//        return tripsInPath;
//    }
//
//    public Trip getTrip(int idOfTrip) {
//        return this.tripsInPath.get(idOfTrip);
//    }
//
//
////    private Trip getLastLeg() {
////        return this.tripsInPath.get(this.tripsInPath.size() - 1);
////    }
////
////    private Trip getFirstleg() {
////        return this.tripsInPath.get(0);
////    }
//
//    @Override
//    public String toString() {
//        return "PathForVehicle{" +
//                " idOfVehicle=" + id +
//                //", costOfPathForAircraft=" + this.getCostOfPath()  +
//                //", shortestPathForAircraft=" + legsInPath +
//                '}';
//    }
//
//
//}
