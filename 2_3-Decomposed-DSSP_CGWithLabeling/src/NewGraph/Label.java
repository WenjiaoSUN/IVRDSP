package NewGraph;

import ColumnGe.MasterProblem;
import Instance.*;
//import ShortestTimeCalculate.Calculator;
import ShortestTimeCalculate.CalculatorRelatedToGivenDepot;
import ShortestTimeCalculate.SolutionOfShortestTimeToDepot;
import Solution.SchedulesReader;
import Solution.Solution;

import java.io.IOException;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;

public class Label {
    private GraphRelatedToGivenDepot graphRelatedToGivenDepot;
    private MasterProblem masterProblem;

    private Node currentNode;// new node including depot and trip two type of class, we can check type to get what we need
    private int whetherDriving;//current working status of this trip
    private ArrayList<TripWithWorkingStatus> sequenceOfTripsWithWorkingStatus;

    private double totalReducedCost;
    private double totalDrivingTime;
    private double totalWorkingTime;
    private BitSet visitedTripId;
    private BitSet unreachableTripId;
    private int endId;
    private boolean whetherBeExtended;
    private CalculatorRelatedToGivenDepot calculatorRelatedToGivenDepot;
    private SolutionOfShortestTimeToDepot solutionOfShortestTimeToDepot;
    private int[] shortestTimes;

    public Label(GraphRelatedToGivenDepot graphRelatedToGivenDepot, MasterProblem masterProblem) {
        this.graphRelatedToGivenDepot = graphRelatedToGivenDepot;
        this.masterProblem = masterProblem;
        Node initialNode = new Node(graphRelatedToGivenDepot.getGivenDepot(), true);
        this.currentNode = initialNode;
        this.whetherDriving = -1;//stand for un-defined
        this.totalReducedCost = 0;
        this.totalDrivingTime = 0;
        this.totalWorkingTime = 0;
        this.sequenceOfTripsWithWorkingStatus = new ArrayList<>();
        this.endId = -1;// means there is no good ends for this starting Trip
        this.visitedTripId = new BitSet(this.graphRelatedToGivenDepot.getInstance().getNbTrips());
        this.unreachableTripId = new BitSet(this.graphRelatedToGivenDepot.getInstance().getNbTrips());
        this.whetherBeExtended = false;
        this.calculatorRelatedToGivenDepot = new CalculatorRelatedToGivenDepot(graphRelatedToGivenDepot);
        this.solutionOfShortestTimeToDepot = calculatorRelatedToGivenDepot.solveWithDijkstra();
        this.shortestTimes = calculatorRelatedToGivenDepot.getDistances();
    }

    public Label(Label label) {// here is for the common attributes which will never change during the
        // other attributes will change according to each iteration
        this.graphRelatedToGivenDepot = label.graphRelatedToGivenDepot;
        this.masterProblem = label.masterProblem;
        this.calculatorRelatedToGivenDepot = label.calculatorRelatedToGivenDepot;
        this.solutionOfShortestTimeToDepot = label.solutionOfShortestTimeToDepot;
        this.shortestTimes = label.shortestTimes;
    }


    public double getTotalReducedCostCost() {
        return totalReducedCost;
    }

    public double getTotalDrivingTime() {
        return totalDrivingTime;
    }

    public double getTotalWorkingTime() {
        return totalWorkingTime;
    }


    public BitSet getVisitedTripId() {
        return visitedTripId;
    }

    public BitSet getUnreachableTripId() {
        return unreachableTripId;
    }

    public ArrayList<TripWithWorkingStatus> getSequenceOfTripsWithWorkingStatus() {
        return sequenceOfTripsWithWorkingStatus;
    }

    public int getEndId() {
        return endId;
    }

    public boolean getCurrentWorkingStatus() {
        int indexOfLastWorkingStatus = this.sequenceOfTripsWithWorkingStatus.size() - 1;
        TripWithWorkingStatus lastTripWithWorkingStatus = this.sequenceOfTripsWithWorkingStatus.get(indexOfLastWorkingStatus);
        boolean workingStatus = lastTripWithWorkingStatus.getDrivingStatus();
        return workingStatus;
    }

    public void setWhetherBeExtended(boolean whetherBeExtended) {
        this.whetherBeExtended = whetherBeExtended;
    }

    public boolean getWhetherBeExtended() {
        return whetherBeExtended;
    }

    public Node getCurrentNode() {
        return currentNode;
    }

    public Label extendTo(Node secondNode, int whetherDriving) {
        String startingDepotType = "startingDepot";
        String endingDepotType = "endingDepot";
        String tripType = "trip";

        Instance instance = this.graphRelatedToGivenDepot.getInstance();
        boolean whetherDrive = false;

//        Label newLabel = new Label(this.graphRelatedToGivenDepot, this.masterProblem);
        Label newLabel = new Label(this);// first copy the common attribute, then in the following need to set value to the  attribute belong to different part

        //case 1: from starting depot to the first starting trip
        if (this.currentNode.getNodeType().equals(startingDepotType)) {
            Depot depot = instance.getDepot(this.currentNode.getId());
            if (!secondNode.getNodeType().equals(tripType)) {
                return null;
            } else if (secondNode.getNodeType().equals(tripType) && instance.getTrip(secondNode.getId()).getIdOfStartCity() != depot.getIdOfCityAsDepot()) {//
                return null;
            } else {
                Trip startingTrip = instance.getTrip(secondNode.getId());
                double gamma = this.masterProblem.getDualValueFromConstraintAvailableDriver();
                double lambda = this.masterProblem.getDualValueFromConstraintNbDriver(startingTrip.getIdOfTrip());
                double beta = this.masterProblem.getDualValueFromConstraintOneDriverDriving(startingTrip.getIdOfTrip());
                newLabel.currentNode = secondNode;
                newLabel.whetherDriving = whetherDriving;

                if (whetherDriving == 1) {
                    whetherDrive = true;
                    newLabel.totalDrivingTime = startingTrip.getArrivalTime() - startingTrip.getDepartureTime();
                    newLabel.totalReducedCost = instance.getFixedCostForDriver() - gamma - lambda - beta;
                } else if (whetherDriving == 0) {
                    whetherDrive = false;
                    newLabel.totalDrivingTime = 0;
                    newLabel.totalReducedCost = instance.getFixedCostForDriver() - gamma - lambda;
                } else {
                    return null;
                }
                newLabel.totalWorkingTime = startingTrip.getArrivalTime() - startingTrip.getDepartureTime();
                TripWithWorkingStatus tripWithWorkingStatus = new TripWithWorkingStatus(startingTrip, whetherDrive);
                /**
                 *  here I need to initlize again because it is not in the common attributes
                 * */
                newLabel.sequenceOfTripsWithWorkingStatus = new ArrayList<>();
                newLabel.sequenceOfTripsWithWorkingStatus.add(tripWithWorkingStatus);

                newLabel.visitedTripId = new BitSet(instance.getNbTrips());
                newLabel.visitedTripId.set(startingTrip.getIdOfTrip());

                //the following for loop is to check other trips maybe unreachable in second NodeWithLabels

                double arrivalTimeOfStartingTrip = startingTrip.getArrivalTime();
                newLabel.unreachableTripId = new BitSet(instance.getNbTrips());
                newLabel.unreachableTripId = (BitSet) newLabel.visitedTripId.clone();

                for (int k = 0; k < instance.getNbTrips(); k++) {
                    Trip followerTrip = instance.getTrip(k);
                    int idOfFollowerTrip = instance.getTrip(k).getIdOfTrip();
                    //Pay attention: here should find all the unreachable node，not only the neighbor,
                    // because maybe there are some nodes could become reachable
                    // add a middle node
                    double departureTimeOfFollowerTrip = followerTrip.getDepartureTime();
                    double arrivalTimeOfFollowerTrip = followerTrip.getArrivalTime();
                    double shortTime_Fol_Depot_AccordingToCalculator = shortestTimes[idOfFollowerTrip];

                    if (departureTimeOfFollowerTrip < startingTrip.getArrivalTime()) {
                        //case1:  follower  departure time is too early, the second trip still not finish arrival
                        newLabel.unreachableTripId.set(idOfFollowerTrip);
                    }
                    //case2:  follower trip can not go back to depot in time
                    else if (arrivalTimeOfFollowerTrip > arrivalTimeOfStartingTrip) {
                        if (this.getTotalWorkingTime() + (startingTrip.getArrivalTime() - startingTrip.getDepartureTime())//because this.current node is the source
                                + arrivalTimeOfFollowerTrip - arrivalTimeOfStartingTrip + shortTime_Fol_Depot_AccordingToCalculator > instance.getMaxWorkingTime()) {
                            // System.out.println("check the label class the untouchable trip is " +idOfFollowerTrip);
                            newLabel.unreachableTripId.set(idOfFollowerTrip);
                        }
                    }
                }
                /**
                 * this is for the first trip, we add this attribute value which is not be shown up in constructor
                 * */
                newLabel.whetherBeExtended = false;
                newLabel.endId = -1;
                return newLabel;

            }

        }

        //case 2: from the last trip to the ending depot
        if (secondNode.getNodeType().equals(endingDepotType)) {
            Depot depot = instance.getDepot(secondNode.getId());
            if (!this.currentNode.getNodeType().equals(tripType)) {
                return null;
            } else if (this.getTotalDrivingTime() > instance.getMaxDrivingTime() || instance.getTrip(this.currentNode.getId()).getIdOfEndCity() != depot.getIdOfCityAsDepot()) {
                //if the current trip driving time exceed the limitation, it should not be extended, or it does not end at a good depot
                return null;
            } else {
                newLabel.currentNode = secondNode;
                newLabel.whetherDriving = whetherDriving;//here should equal to -1

                newLabel.totalReducedCost = this.getTotalReducedCostCost();
                newLabel.totalDrivingTime = this.getTotalDrivingTime();
                newLabel.totalWorkingTime = this.getTotalWorkingTime();
                newLabel.sequenceOfTripsWithWorkingStatus = new ArrayList<>(this.sequenceOfTripsWithWorkingStatus);
                newLabel.visitedTripId = (BitSet) this.visitedTripId.clone();
                newLabel.unreachableTripId = (BitSet) this.unreachableTripId.clone();
                newLabel.endId = depot.getIndexOfDepotAsEndingPoint();

            }

        }


        //case3: general case, add trip after the last predecessor
        //judge whether the current trip can be extended to the parameter trip, which means the two trips can be connected,
        // Pay Attention: and the current driving time is not exceed the maximum limitation
        //if it could extend, update the label
        //otherwise, it will return null;
        if (this.currentNode.getNodeType().equals(tripType) && secondNode.getNodeType().equals(tripType)) {
            if (instance.getConnectionTime(this.currentNode.getId(), secondNode.getId()) > instance.getMaxPlanTime()
                    || this.getTotalDrivingTime() > instance.getMaxDrivingTime()) {
                // if the two trip are not connected or the current trip driving time already exceed the limitation, then it should not be extended
                newLabel = null;
            } else {
                Trip firstTrip = instance.getTrip(this.currentNode.getId());
                Trip tripInSecondNode = instance.getTrip(secondNode.getId());
                double lameda = this.masterProblem.getDualValueFromConstraintNbDriver(tripInSecondNode.getIdOfTrip());
                double beta = this.masterProblem.getDualValueFromConstraintOneDriverDriving(tripInSecondNode.getIdOfTrip());
                double zeta = this.masterProblem.getDualValueFromConstraintLinkShortConnection(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip());
                newLabel.currentNode = secondNode;
                newLabel.whetherDriving = whetherDriving;

                double whetherDrivingFormer = this.whetherDriving;
                if (whetherDrivingFormer == 1 && whetherDriving == 1) {//case 1: both trip i and j driving
                    whetherDrive = true;
//                    newLabel.totalPathCost = this.totalPathCost + instance.getIdleTimeCostForDriver(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip());
                    newLabel.totalDrivingTime = this.getTotalDrivingTime() + tripInSecondNode.getArrivalTime() - tripInSecondNode.getDepartureTime();

                    if (instance.getConnectionTime(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip()) <= instance.getShortConnectionTimeForDriver()) {//the current trip and try to extended one is short connection
                        newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip())
                                - lameda - beta - zeta;

                    } else {//not short connection
                        newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip())
                                - lameda - beta;
                    }

                } else if (whetherDrivingFormer == 1 && whetherDriving == 0) {//case 2: i driving j passenger
                    whetherDrive = false;

                    newLabel.totalDrivingTime = this.getTotalDrivingTime();
                    if (instance.getConnectionTime(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip()) <= instance.getShortConnectionTimeForDriver()) {//the current trip and try to extended one is short connection
                        newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip())
                                + instance.getCostForChangeOver()
                                - lameda - zeta;
                    } else {//not short connection
                        newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip())
                                + instance.getCostForChangeOver()
                                - lameda;
                    }
                } else if (whetherDrivingFormer == 0 && whetherDriving == 1) {//case3: i passenger j driving
                    whetherDrive = true;

                    newLabel.totalDrivingTime = this.getTotalDrivingTime() + tripInSecondNode.getArrivalTime() - tripInSecondNode.getDepartureTime();

                    if (instance.getConnectionTime(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip()) <= instance.getShortConnectionTimeForDriver()) {//the current trip and try to extended one is short connection
                        //driver will drive in the following trip
                        newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip())
                                + instance.getCostForChangeOver()
                                - lameda - beta - zeta;
                    } else {//not short connection
                        newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip())
                                + instance.getCostForChangeOver()
                                - lameda - beta;
                        ;
                    }

                } else if (whetherDrivingFormer == 0 && whetherDriving == 0) {
                    whetherDrive = false;

                    newLabel.totalDrivingTime = this.getTotalDrivingTime();
                    if (instance.getConnectionTime(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip()) <= instance.getShortConnectionTimeForDriver()) {//the current trip and try to extended one is short connection
                        //driver will drive in the following trip
                        newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip())
                                - lameda - zeta;
                    } else {//not short connection
                        newLabel.totalReducedCost = totalReducedCost + instance.getIdleTimeCostForDriver(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip())
                                - lameda;
                    }
                } else {
                    newLabel = null;
                }
                newLabel.totalWorkingTime = this.getTotalWorkingTime() + instance.getConnectionTime(firstTrip.getIdOfTrip(), tripInSecondNode.getIdOfTrip())
                        + tripInSecondNode.getArrivalTime() - tripInSecondNode.getDepartureTime();

                TripWithWorkingStatus tripWithWorkingStatus = new TripWithWorkingStatus(tripInSecondNode, whetherDrive);
                newLabel.sequenceOfTripsWithWorkingStatus = new ArrayList<>(this.sequenceOfTripsWithWorkingStatus);//得先复制原来的，然后再添加
                newLabel.sequenceOfTripsWithWorkingStatus.add(tripWithWorkingStatus);

                newLabel.visitedTripId = (BitSet) (this.visitedTripId.clone());//here we should copy the previous trip
                newLabel.visitedTripId.set(tripInSecondNode.getIdOfTrip());//then add the new trip

                /**
                 * this is the part which is not belong to the comment attribute value
                 * */
                newLabel.endId = -1;

                //here is to get the untouchable trip id set
                newLabel.unreachableTripId = (BitSet) newLabel.visitedTripId.clone();
                Trip tripInFirstNode = firstTrip;
                double arrivalTimeOfSecondTip = tripInSecondNode.getArrivalTime();

                for (int k = 0; k < instance.getNbTrips(); k++) {
                    Trip followerTrip = instance.getTrip(k);
                    double departureTimeOfFollowerTrip = followerTrip.getDepartureTime();
                    double arrivalTimeOfFollowerTrip = followerTrip.getArrivalTime();

                    int idOfFollowerTrip = instance.getTrip(k).getIdOfTrip();
                    double shortTime_Fol_Depot_AccordingToCalculator = shortestTimes[idOfFollowerTrip];
                    if (departureTimeOfFollowerTrip < arrivalTimeOfSecondTip) {
                        //case1:  follower trip departure time is too early before the second trip finished
                        newLabel.unreachableTripId.set(idOfFollowerTrip);
                    } else if (arrivalTimeOfFollowerTrip > arrivalTimeOfSecondTip) {
                        //case2:  follower trip arrival time is behind the second trip (we don't need to consider whether they are neighboor or not)
                        // but it can not go back to the good depot in time
                        if (this.getTotalWorkingTime() + tripInSecondNode.getArrivalTime() - tripInFirstNode.getArrivalTime()
                                + arrivalTimeOfFollowerTrip - arrivalTimeOfSecondTip + shortTime_Fol_Depot_AccordingToCalculator > instance.getMaxWorkingTime()) {
                            newLabel.unreachableTripId.set(idOfFollowerTrip);
                        }

                    }

                }

            }
        }
        return newLabel;
    }

    public boolean checkAtLeastOneIsDriving() {
        boolean atLeastOneDriving = false;
        for (TripWithWorkingStatus tripWithWorkingStatus : this.sequenceOfTripsWithWorkingStatus) {
            if (tripWithWorkingStatus.getDrivingStatus()) {
                atLeastOneDriving = true;
                break;
            }
        }
        return atLeastOneDriving;
    }

    public boolean whetherThisDominatesUnderSameDrivingStatus(Label label) {
        //todo: 2 break them each step
        BitSet interSection = (BitSet) label.unreachableTripId.clone();
        interSection.and(this.unreachableTripId);
        boolean whetherThisDominates = false;
        double reducedCost_This = this.getTotalReducedCostCost();
        double reducedCost_Label = label.getTotalReducedCostCost();
        double totalWorkingTime_This = this.getTotalWorkingTime();
        double totalWorkingTime_Label = label.getTotalWorkingTime();
        double totalDrivingTime_This = this.getTotalDrivingTime();
        double totalDrivingTime_Label = label.getTotalDrivingTime();
        BitSet unreachableTrip_This = this.getUnreachableTripId();
        BitSet unreachableTrip_Label = label.getUnreachableTripId();
        boolean isSubSet = interSection.equals(unreachableTrip_This);

        if (reducedCost_This <= reducedCost_Label) {
            if (reducedCost_This < reducedCost_Label) {
                if (totalWorkingTime_This <= totalWorkingTime_Label) {
                    if (totalWorkingTime_This < totalWorkingTime_Label) {
                        if (totalDrivingTime_This <= totalDrivingTime_Label) {
                            if (totalDrivingTime_This < totalDrivingTime_Label) {
                                if (isSubSet) {
                                    //case1:reduced cost<; working time<; driving time<;proper subset
                                    //case2:  reduced cost<; working time<; driving time<; subset(==)
                                    whetherThisDominates = true;
                                }

                            } else {// if reduceCost<; if working time<; but driving==
                                if (isSubSet) {
                                    //case3: reduced cost<; working time<; driving time=;proper subset
                                    //case4:  reduced cost<; working time<; driving time=; subset(==)
                                    whetherThisDominates = true;
                                }
                            }
                        }
                    } else { // if reduced cost is < ; working time  ==
                        if (totalDrivingTime_This <= totalDrivingTime_Label) {
                            if (totalDrivingTime_This < totalDrivingTime_Label) {//if reduced cost is < ; working time  ==, driving time<
                                if (isSubSet) {
                                    // case5: reduced cost<; working time=; driving time<;proper subset
                                    // case6: reduced cost<; working time=; driving time<; subset(=)
                                    whetherThisDominates = true;
                                }
                            } else {// if reduced cost is < ; working time  == ;driving time==
                                if (isSubSet) {
                                    // case7: reduced cost<; working time=; driving time=; proper subset
                                    // case8: reduced cost<; working time=; driving time=; subset(=)
                                    whetherThisDominates = true;
                                } else {
                                    whetherThisDominates = false;
                                }
                            }
                        }

                    }
                }
            } else {// the reduced cost==
                if (totalWorkingTime_This <= totalWorkingTime_Label) {
                    if (totalWorkingTime_This < totalWorkingTime_Label) {
                        if (totalDrivingTime_This <= totalDrivingTime_Label) {
                            if (totalDrivingTime_This < totalDrivingTime_Label) {// the reduced cost==; workingTime<; driving time<
                                if (isSubSet) {
                                    //case 9: the reduced cost==; workingTime<; driving time<; proper subset
                                    //case 10: the reduced cost==; workingTime<; driving time<; subset =
                                    whetherThisDominates = true;
                                }
                            } else {//// the reduced cost== ;working time<; driving time ==
                                if (isSubSet) {
                                    // case 11: the reduced cost== ;working time<; driving time == ;proper subset<
                                    // case 12: the reduced cost== ;working time<; driving time == ; subset=
                                    whetherThisDominates = true;

                                }
                            }
                        }

                    } else {// if this reduced == ; if workingTime==
                        if (totalDrivingTime_This <= totalDrivingTime_Label) {
                            if (totalDrivingTime_This < totalDrivingTime_Label) {
                                if (isSubSet) {
                                    //case13: if this reduced == ; if workingTime== driving time< proper subset
                                    //case14:if this reduced == ; if workingTime== driving time<  subset=
                                    whetherThisDominates = true;
                                }
                            } else {// if this reduced == ; if workingTime==; driving time=='
                                if (isSubSet) {
                                    if (!unreachableTrip_This.equals(unreachableTrip_Label)) {
                                        //case15: if this reduced == ; if workingTime== ;driving time= ;proper subset
                                        whetherThisDominates = true;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        return whetherThisDominates;
    }

    public boolean whetherThisDominatesUnderDifferentDrivingStatus(Label label) {
        double changeOverCost = this.graphRelatedToGivenDepot.getInstance().getCostForChangeOver();// this should not related to the trip i and j

        BitSet interSection = (BitSet) label.unreachableTripId.clone();
        interSection.and(this.unreachableTripId);
        boolean whetherThisDominates = false;
        double reducedCost_This = this.getTotalReducedCostCost();
        double reducedCost_Label = label.getTotalReducedCostCost();
        double totalWorkingTime_This = this.getTotalWorkingTime();
        double totalWorkingTime_Label = label.getTotalWorkingTime();
        double totalDrivingTime_This = this.getTotalDrivingTime();
        double totalDrivingTime_Label = label.getTotalDrivingTime();
        BitSet unreachableTrip_This = this.getUnreachableTripId();
        BitSet unreachableTrip_Label = label.getUnreachableTripId();
        boolean isSubSet = interSection.equals(unreachableTrip_This);


        if (reducedCost_This +changeOverCost<= reducedCost_Label) {
            if (reducedCost_This +changeOverCost< reducedCost_Label) {
                if (totalWorkingTime_This <= totalWorkingTime_Label) {
                    if (totalWorkingTime_This < totalWorkingTime_Label) {
                        if (totalDrivingTime_This <= totalDrivingTime_Label) {
                            if (totalDrivingTime_This < totalDrivingTime_Label) {
                                if (isSubSet) {
                                    //case1:reduced cost<; working time<; driving time<;proper subset
                                    //case2:  reduced cost<; working time<; driving time<; subset(==)
                                    whetherThisDominates = true;
                                }

                            } else {// if reduceCost<; if working time<; but driving==
                                if (isSubSet) {
                                    //case3: reduced cost<; working time<; driving time=;proper subset
                                    //case4:  reduced cost<; working time<; driving time=; subset(==)
                                    whetherThisDominates = true;
                                }
                            }
                        }
                    } else { // if reduced cost is < ; working time  ==
                        if (totalDrivingTime_This+changeOverCost <= totalDrivingTime_Label) {
                            if (totalDrivingTime_This +changeOverCost< totalDrivingTime_Label) {//if reduced cost is < ; working time  ==, driving time<
                                if (isSubSet) {
                                    // case5: reduced cost<; working time=; driving time<;proper subset
                                    // case6: reduced cost<; working time=; driving time<; subset(=)
                                    whetherThisDominates = true;
                                }
                            } else {// if reduced cost is < ; working time  == ;driving time==
                                if (isSubSet) {
                                    // case7: reduced cost<; working time=; driving time=; proper subset
                                    // case8: reduced cost<; working time=; driving time=; subset(=)
                                    whetherThisDominates = true;
                                } else {
                                    whetherThisDominates = false;
                                }
                            }
                        }

                    }
                }
            } else {// the reduced cost==
                if (totalWorkingTime_This +changeOverCost<= totalWorkingTime_Label) {
                    if (totalWorkingTime_This+changeOverCost < totalWorkingTime_Label) {
                        if (totalDrivingTime_This <= totalDrivingTime_Label) {
                            if (totalDrivingTime_This < totalDrivingTime_Label) {// the reduced cost==; workingTime<; driving time<
                                if (isSubSet) {
                                    //case 9: the reduced cost==; workingTime<; driving time<; proper subset
                                    //case 10: the reduced cost==; workingTime<; driving time<; subset =
                                    whetherThisDominates = true;
                                }
                            } else {//// the reduced cost== ;working time<; driving time ==
                                if (isSubSet) {
                                    // case 11: the reduced cost== ;working time<; driving time == ;proper subset<
                                    // case 12: the reduced cost== ;working time<; driving time == ; subset=
                                    whetherThisDominates = true;

                                }
                            }
                        }

                    } else {// if this reduced == ; if workingTime==
                        if (totalDrivingTime_This+changeOverCost <= totalDrivingTime_Label) {
                            if (totalDrivingTime_This+changeOverCost < totalDrivingTime_Label) {
                                if (isSubSet) {
                                    //case13: if this reduced == ; if workingTime== driving time< proper subset
                                    //case14:if this reduced == ; if workingTime== driving time<  subset=
                                    whetherThisDominates = true;
                                }
                            } else {// if this reduced == ; if workingTime==; driving time=='
                                if (isSubSet) {
                                    if (!unreachableTrip_This.equals(unreachableTrip_Label)) {
                                        //case15: if this reduced == ; if workingTime== ;driving time= ;proper subset
                                        whetherThisDominates = true;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        return whetherThisDominates;


        // System.out.println(" now we can compare the two labels");
//        if ((this.getTotalReducedCostCost() + changeOverCost < label.getTotalReducedCostCost()//current reduced cost is less than label
//                && this.getTotalDrivingTime() <= label.getTotalDrivingTime()//current working time is less than the other label
//                && this.getTotalWorkingTime() <= label.getTotalWorkingTime()//current working time is less than the other label
//                && interSection.equals(this.unreachableTripId)// untouchable trips of this label is the subset of the comparing label
//        ) || (
//                this.getTotalReducedCostCost() + changeOverCost <= label.getTotalReducedCostCost()//current reduced cost is less than label
//                        && this.getTotalDrivingTime() < label.getTotalDrivingTime()//current working time is less than the other label
//                        && this.getTotalWorkingTime() <= label.getTotalWorkingTime()//current working time is strict less than the other label
//                        && interSection.equals(this.unreachableTripId)// untouchable trips of this label is the subset of the comparing label
//
//        ) || (this.getTotalReducedCostCost() + changeOverCost <= label.getTotalReducedCostCost()//current reduced cost is less than label
//                && this.getTotalDrivingTime() <= label.getTotalDrivingTime()//current working time is less than the other label
//                && this.getTotalWorkingTime() < label.getTotalWorkingTime()//current working time is strict less than the other label
//                && interSection.equals(this.unreachableTripId) && (!label.unreachableTripId.equals(this.unreachableTripId))// unreachable trips of this label is the  proper subset (真子集) of the comparing label
//
//        )
//        ) {
//            whetherThisDominates = true;
//            // System.out.println("this label " + this + "dominates and  label" + label);
//        }
//
//        return whetherThisDominates;
    }

    public boolean checkWhetherDrivingStatusIsSame(Label label) {
        if (this.currentNode == label.currentNode && this.getCurrentWorkingStatus() == label.getCurrentWorkingStatus()) {
            return true;
        } else if (this.currentNode == label.currentNode && this.getCurrentWorkingStatus() != label.getCurrentWorkingStatus()) {
            return false;

        } else {
            System.out.println(" We cannot compare the current label with " + label);
            return false;
        }
    }

    Comparator<Label> labelComparator = new Comparator<Label>() {
        @Override
        public int compare(Label label1, Label label2) {
            // 按 reduced cost 比较两个 Label 对象
            double reducedCost1 = label1.getTotalReducedCostCost();
            double reducedCost2 = label2.getTotalReducedCostCost();

            // 返回比较结果（按 reduced cost 升序排列）
            return Double.compare(reducedCost1, reducedCost2);
        }
    };


    @Override
    public String toString() {
        return
//                "Label{" +

//                "currentNode=" + currentNode +

                ", totalReducedCost=" + totalReducedCost +
//                ", totalDrivingTime=" + totalDrivingTime +
//                ", totalWorkingTime=" + totalWorkingTime +
//                ", visitedTripId=" + visitedTripId +
//
//                ", endId=" + endId +
                        '}';
    }

    public static void main(String[] args) {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips050_combPer0.0.txt");
        Instance instance = reader.readFile();
        System.out.println(instance);

        SchedulesReader schedulesReader = null;
        try {
            schedulesReader = new SchedulesReader("feaSol_nbCity05_Size180_Day1_nbTrips050_combPer0.0.txt", instance);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        //scheduleSolution_inst_nbCity05_Size180_Day1_nbTrips020_combPer0.0
        Solution initialSchedules = schedulesReader.readFile();
        System.out.println(initialSchedules);
        System.out.println("initialColumns: " + initialSchedules.getDriverSchedules().size());

        MasterProblem masterProblem = new MasterProblem(instance, initialSchedules);


        Node node1 = new Node(instance.getDepot(0), true);//Depot0: 20 22 3
        Node node2 = new Node(instance.getTrip(1));//Trip1: 3 2 246 281 1
        Node node3 = new Node(instance.getDepot(1), false);
        Node node4 = new Node(instance.getTrip(2));//Trip2: 2 0 322 369 1
        GraphRelatedToGivenDepot graphRelatedToGivenDepot = new GraphRelatedToGivenDepot(instance, instance.getDepot(0));

        Label label1 = new Label(graphRelatedToGivenDepot, masterProblem);
        System.out.println("the default label" + label1);
        Label label2 = label1.extendTo(node1, -1);
        System.out.println("check the label2 " + label2);
//        Label label3 = label2.extendTo(node2, 1);
//        node1.addLabel(label2);


        System.out.println("from the default label to Trip2" + label1.extendTo(node4, 1));
        System.out.println("check whether label 1 dominates label 2" + label1.whetherThisDominatesUnderSameDrivingStatus(label2));
    }
}
