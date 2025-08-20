package Solution;

import Instance.Instance;
import Instance.Trip;

import java.util.ArrayList;

public class Route {
    private Instance instance;
//    private ArrayList<Trip> vehiclePath;
    private ArrayList<Node> nodes;

    public Route(Instance instance) {
        this.instance = instance;
//        this.vehiclePath = new ArrayList<>();
        this.nodes = new ArrayList<>();
    }

    public ArrayList<Node> getNodes() {
        return nodes;
    }

    public void addTripInNodes(Node node){
        this.nodes.add(node);
    }

    public Node getNode(int index){
       return this.nodes.get(index);
    }

    public int getIdOfStartDepot() {

        return this.nodes.get(0).getId();
    }

    public int getIdOfEndingDepot() {

        return this.nodes.get(this.nodes.size()-1).getId();
    }
//
//
    public double getIdleTimeCostOfVehiclePath() {
        double cost = 0;
        for (int i = 1; i < this.nodes.size() - 2; i++) {
            int idOfFormerTrip = this.nodes.get(i).getId();
            int idOfLatterTrip = this.nodes.get(i + 1).getId();
            if (this.instance.getIdleTimeCostForVehicle(idOfFormerTrip, idOfLatterTrip) < Double.MAX_VALUE) {
                cost = cost + this.instance.getIdleTimeCostForVehicle(idOfFormerTrip, idOfLatterTrip);
                cost = Math.round(100.0 * cost) / 100.0;
            } else {
                System.out.println("ERROR !!!! method getCostOfPathForVehicle in class PathForVehicle");
                System.out.println("idOfFormerTrip = " + idOfFormerTrip);
                System.out.println("idOfLatterTrip = " + idOfLatterTrip);
            }
        }
        return cost;
    }

    public boolean whetherPresentTrip(int idTrip){
        boolean whetherPresent=false;
        for(int n=0;n<nodes.size();n++){
            Node node= this.nodes.get(n);
            if(node.getNodeType()=="trip"){
                int idTripInNodesList=node.getId();
                if(idTripInNodesList==idTrip){
                    whetherPresent=true;
                    break;
                }
            }else {
                System.out.println("we cannot compare the depot with trip type");
            }
        }
        return whetherPresent;
    }

    public boolean whetherSuccessiveTwoTrip(int idFirstTrip, int idSecondTrip){
        boolean whetherSuccessive=false;
        for(int n=0;n<nodes.size()-1;n++){
            Node node1=this.nodes.get(n);
            Node node2=this.nodes.get(n+1);
            if(node1.getNodeType()=="trip"&&node2.getNodeType()=="trip"){
                int idTrip1=node1.getId();
                int idTrip2=node2.getId();
                if(idTrip1==idFirstTrip&&idTrip2==idSecondTrip){
                    whetherSuccessive=true;
                    break;
                }
            }
        }
        return whetherSuccessive;
    }


    /**
     * This is the last part, which is to check whether the path is feasible 1,2,3 steps ; In the meantime to create the basic some
     * when we set a cost, the arc has exist, so we already consider the min-plan time, it don't need to check? Yes because we give the arc
     * 1.check the leg is  start and the end are satified for each the aircraft and crew?// We dont need now I think
     * 2.check if the path, the every former leg destination == the latter origin?
     * if(this.instance.getLeg(i).getDestination().equals(this.instance.getLeg(j).getOrigin()))
     * 3.cost is correct be compute?
     * <p>
     * ps:In order to check all the leg has been visited, we need a method to tell us whether it has been showed in this path
     */

    @Override
    public String toString() {
        //iDVehicle; nbTrips; idStartDepot; Arraylist of [trip id]; idEndDepot
//        String s = vehiclePath.size() + " " + this.getIdOfStartDepot();

//        for (int i = 0; i < vehiclePath.size(); i++) {
//            s += " " + vehiclePath.get(i).getIdOfTrip();
//        }
//        s += " " + this.getIdOfEndingDepot();
//        return s;

        String s = this.nodes.size()-2 + " " + this.nodes.get(0).getId();
        for (int i = 1; i < this.nodes.size()-1;i++) {
            s += " " + this.nodes.get(i).getId();
        }
        s += " " + this.nodes.get(this.nodes.size()-1).getId();
        return s;

    }


}
