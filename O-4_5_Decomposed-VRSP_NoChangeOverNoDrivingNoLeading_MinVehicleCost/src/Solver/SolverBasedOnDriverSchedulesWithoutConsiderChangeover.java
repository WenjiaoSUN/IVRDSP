package Solver;

import Instance.Instance;
import Instance.Vehicle;
import Instance.Instance;
import Instance.InstanceReader;
import Solution.*;
import ilog.concert.*;
import ilog.cplex.IloCplex;
import Instance.Trip;
import Instance.Depot;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;

public class SolverBasedOnDriverSchedulesWithoutConsiderChangeover {
    private Instance instance;
    private Schedules schedules;
    private IloNumVar[] varNbVehicleSourceDepotArc;// here is thd depot xsp
    private IloNumVar[] varNbVehicleDepotSinkArc;// here is the depot xpt
    private IloNumVar[][] varNbVehicleTravelArc;// here is the vehicle xij
    private IloNumVar[][] varWhetherShortCombine;//  kappa ij
    private int nbVehicle;
    private int nbTrip;
    private int nbNodes;
    private int nbDepot;

    private IloCplex cplex;

    private double lowerBound;
    private double upperBound;

    private double timeInMilliSec;

    public SolverBasedOnDriverSchedulesWithoutConsiderChangeover(Instance instance, Schedules schedules) {
        this.instance = instance;
        this.schedules = schedules;
        this.nbVehicle = instance.getMaxNbDriverAvailable();//schedules.getSchedules().size() here we limit the nb Vehicle will not exceed the nb Driver schedules
        this.nbTrip = instance.getNbTrips();
        this.nbDepot = instance.getNbDepots();
        this.nbNodes = nbTrip + 2 * nbDepot;

    }

    public Routes solveWithCplex() {
        int numVars;
        int numConstraints;

        try {
            cplex = new IloCplex();
            defineDecisionVariables();
            defineObjectiveFunction();
            cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotSinkArc();
            cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotTripArc();
            cnstRelationshipOfVehicleDepotSinkArcAndVehicleDepotTripArc();
            cnstVehicleFlowConstraintForTrip();
            cnstNbVehicleInTrip();
            cnstChangeVehicleBetweenCombinedTripsDuringVehicleShortConnectionTime();
            cnstChangeOverDuringDriverShortConnectionTime();

            // 5. export the model
            cplex.exportModel("modelOfRoutingAndScheduling.lp");
            cplex.setParam(IloCplex.Param.TimeLimit, 3600); // limit the time to 1 hour (3600 seconds)
            cplex.setParam(IloCplex.Param.Threads, 1);
            cplex.setParam(IloCplex.Param.Emphasis.MIP, 1);

            // 6. solve
            numVars = cplex.getNcols();
            numConstraints = cplex.getNrows();
            System.out.println("nbVars: " + numVars);
            System.out.println("nbConstraints: " + numConstraints);
            long startTime = System.currentTimeMillis();

            if (cplex.solve()) {
                System.out.println("problem solved!");
                this.timeInMilliSec = (int) (System.currentTimeMillis() - startTime);
                this.lowerBound = this.cplex.getBestObjValue();  // getBestObjValue will give the low bound
                this.upperBound = this.cplex.getObjValue();
                printSolutionAfterSolve();
                return getVehicleRoutesFromCplex();

            } else {
                System.out.println(cplex.getStatus());
                this.timeInMilliSec = (int) (System.currentTimeMillis() - startTime);
                this.lowerBound = 0;
                this.upperBound = Integer.MAX_VALUE;
                return null;
            }

        } catch (IloException e) {
            System.out.println("exception");
            e.printStackTrace();
            System.exit(-1);
            throw new RuntimeException(e);
        } finally {
            if (this.cplex != null) {
                this.cplex.close();
                this.cplex.end();
            }
        }
    }

    public void defineDecisionVariables() throws IloException {
        int maxDemandVehicle = 2;
        //1 define the range of the variables 变量的维数
        varNbVehicleSourceDepotArc = new IloNumVar[nbDepot];
        varNbVehicleDepotSinkArc = new IloNumVar[nbDepot];
        varNbVehicleTravelArc = new IloNumVar[nbNodes][nbNodes];
        varWhetherShortCombine = new IloNumVar[nbTrip][nbTrip];// only for the combined short connection

        //2 define the type of the variables and the range 变量的类型及取值范围声明
        for (int p = 0; p < this.nbDepot; p++) {
            varNbVehicleSourceDepotArc[p] = cplex.intVar(0, nbVehicle, "x_s_" + p);
            varNbVehicleDepotSinkArc[p] = cplex.intVar(0, nbVehicle, "x_" + p + "_t");
        }

        for (int i = 0; i < nbNodes; i++) {
            for (int j = 0; j < nbNodes; j++) {
                if (i < nbTrip && j < nbTrip) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        varNbVehicleTravelArc[i][j] = cplex.intVar(0, maxDemandVehicle, "x_" + i + "_" + j);
                    }
                } else {
                    varNbVehicleTravelArc[i][j] = cplex.intVar(0, maxDemandVehicle, "x_" + i + "_" + j);

                }
            }
        }
        for (int i = 0; i < nbTrip; i++) {
            Trip trip_i = instance.getTrip(i);
            for (int j = 0; j < nbTrip; j++) {
                Trip trip_j = instance.getTrip(j);
                if (trip_i.getNbVehicleNeed() > 1.99 && trip_j.getNbVehicleNeed() > 1.99
                        && (instance.getConnectionTime(trip_i.getIdOfTrip(), trip_j.getIdOfTrip()) <= instance.getMaxPlanTime())
                ) {
                    if (instance.getConnectionTime(trip_i.getIdOfTrip(), trip_j.getIdOfTrip()) <= instance.getShortConnectionTimeForVehicle()) {
                        varWhetherShortCombine[i][j] = cplex.boolVar("x_" + i + "_" + j);// 布尔
                    }
                }
            }
        }
    }

    public void defineObjectiveFunction() throws IloException {

        IloLinearNumExpr obj = cplex.linearNumExpr();

        for (int p = 0; p < nbDepot; p++) {
            obj.addTerm(varNbVehicleSourceDepotArc[p], instance.getFixedCostForVehicle());
        }

        for (int i = 0; i < nbTrip; i++) {
            for (int j = 0; j < nbTrip; j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                    if (instance.getIdleTimeCostForVehicle(i, j) < Integer.MAX_VALUE) {
                        obj.addTerm(varNbVehicleTravelArc[i][j], instance.getIdleTimeCostForVehicle(i, j));
                    }
                }
            }
        }

        IloObjective objective = cplex.addMinimize(obj);
    }


    private void cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotSinkArc() throws IloException {
        for (int k = 0; k < nbDepot; k++) {
            IloLinearNumExpr exprVehicleSourceDepot = cplex.linearNumExpr();
            IloLinearNumExpr exprVehicleDepotSink = cplex.linearNumExpr();
            exprVehicleSourceDepot.addTerm(varNbVehicleSourceDepotArc[k], 1);
            exprVehicleDepotSink.addTerm(varNbVehicleDepotSinkArc[k], 1);
            IloConstraint constraint = cplex.addEq(exprVehicleSourceDepot, exprVehicleDepotSink, "Vehicle Dp" + k + "So&Si");
        }
    }

    //constraint (4) flow constraint for the depot and the source
    private void cnstRelationshipOfVehicleSourceDepotArcAndVehicleDepotTripArc() throws IloException {
        for (int k = 0; k < instance.getNbDepots(); k++) {
            IloLinearNumExpr exprVehicleSourceDepot = cplex.linearNumExpr();
            IloLinearNumExpr exprVehicleDepotTrip = cplex.linearNumExpr();
            exprVehicleSourceDepot.addTerm(varNbVehicleSourceDepotArc[k], 1);
            Depot depot = instance.getDepot(k);
            int indexOfDepotAsStartingPoint = depot.getIndexOfDepotAsStartingPoint();
            for (int j = 0; j < instance.getNbTrips(); j++) {
                Trip trip = instance.getTrip(j);
                if (trip.getIdOfStartCity() == depot.getIdOfCityAsDepot()) {//only when the trip start from the depot
                    exprVehicleDepotTrip.addTerm(varNbVehicleTravelArc[indexOfDepotAsStartingPoint][j], 1);
                }
            }
            IloConstraint constraint = cplex.addEq(exprVehicleSourceDepot, exprVehicleDepotTrip, "Vehicle Dp_" + k + "SoFlow");
        }
    }


    //constraint (5) flow constraint for the depot and sink
    private void cnstRelationshipOfVehicleDepotSinkArcAndVehicleDepotTripArc() throws IloException {
        for (int v = 0; v < nbVehicle; v++) {// here shouldnt 2025.1.22
            for (int k = 0; k < instance.getNbDepots(); k++) {
                IloLinearNumExpr exprVehicleDepotSink = cplex.linearNumExpr();
                IloLinearNumExpr exprVehicleTripDepot = cplex.linearNumExpr();
                exprVehicleDepotSink.addTerm(varNbVehicleDepotSinkArc[k], 1);
                Depot depot = instance.getDepot(k);
                int indexOfDepotAsEndingPoint = depot.getIndexOfDepotAsEndingPoint();
                for (int i = 0; i < instance.getNbTrips(); i++) {
                    Trip trip = instance.getTrip(i);
                    if (trip.getIdOfEndCity() == depot.getIdOfCityAsDepot()) {//only when the trip start from the depot
                        exprVehicleTripDepot.addTerm(varNbVehicleTravelArc[i][indexOfDepotAsEndingPoint], 1);
                    }
                }
                IloConstraint constraint = cplex.addEq(exprVehicleDepotSink, exprVehicleTripDepot, "Vehicle " + "Dp" + k + "SiFlow");
            }
        }
    }

    // this FlowConstraint about the trip, which is constraint (6) in paper
    private void cnstVehicleFlowConstraintForTrip() throws IloException {
        for (int i = 0; i < nbTrip; i++) {
            IloLinearNumExpr exprFlowEnter = cplex.linearNumExpr();
            IloLinearNumExpr exprFlowOut = cplex.linearNumExpr();
            //Starting with trip i
            if (instance.whetherVehicleCanStartWithTrip(i)) {
                for (int k = 0; k < nbDepot; k++) {
                    Depot depot = instance.getDepot(k);
                    if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                        exprFlowEnter.addTerm(varNbVehicleTravelArc[depot.getIndexOfDepotAsStartingPoint()][i], 1);
                    }
                }
            }
            //Ending with trip i
            if (instance.whetherVehicleCanEndAtTrip(i)) {
                for (int k = 0; k < nbDepot; k++) {
                    Depot depot = instance.getDepot(k);
                    if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                        exprFlowOut.addTerm(varNbVehicleTravelArc[i][depot.getIndexOfDepotAsEndingPoint()], 1);
                    }
                }
            }
            //general case
            for (int j = 0; j < nbTrip; j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(j, i) <= instance.getMaxPlanTime()) {
                    exprFlowEnter.addTerm(varNbVehicleTravelArc[j][i], 1);
                }

                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                    exprFlowOut.addTerm(varNbVehicleTravelArc[i][j], 1);
                }
            }
            IloConstraint constraint = cplex.addEq(exprFlowOut, exprFlowEnter, "Vehicle " + "Trip" + i + "Flow");
        }
    }

    private void cnstNbVehicleInTrip() throws IloException {
        // count the number of vehicles go out from trip i,
        // in each trip the total number of vehicle arcs equals required number of vehicles
        for (int i = 0; i < nbTrip; i++) {
            IloLinearNumExpr expr = cplex.linearNumExpr();
            //first case: some vehicle can leave i enter the depot
            // then the vehicle go out to depot, then we need to know where is i end to obtain the out arc
            if (instance.whetherVehicleCanEndAtTrip(i)) {
                for (int k = 0; k < nbDepot; k++) {
                    Depot depot = instance.getDepot(k);
                    int indexOfDepotAsEndingPoint = depot.getIndexOfDepotAsEndingPoint();
                    if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                        expr.addTerm(varNbVehicleTravelArc[i][indexOfDepotAsEndingPoint], 1);
                    }
                }
            }
            // second case some vehicle leave i to another trip j behind
            for (int j = 0; j < nbTrip; j++) {
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                    expr.addTerm(varNbVehicleTravelArc[i][j], 1);//------here we need assign the number of vehicles in each trip
                }
            }
            IloRange constraint = cplex.addEq(expr, instance.getTrip(i).getNbVehicleNeed(), "Trip" + i + "nbV");
        }
    }

    private void cnstChangeVehicleBetweenCombinedTripsDuringVehicleShortConnectionTime() throws IloException {
        for (int i = 0; i < nbTrip; i++) {
            if (instance.getTrip(i).getNbVehicleNeed() >= 1.99) {
                int nbVehicleInTripI = instance.getTrip(i).getNbVehicleNeed();
                int min = nbVehicleInTripI;
                for (int j = 0; j < nbTrip; j++) {
                    if (instance.getTrip(j).getNbVehicleNeed() >= 1.99) {
                        int nbVehicleInTripJ = instance.getTrip(j).getNbVehicleNeed();
                        if (nbVehicleInTripJ < min) {
                            min = nbVehicleInTripJ;
                        }
                        if (instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForVehicle()) {
                            IloLinearNumExpr exprX = cplex.linearNumExpr();
                            exprX.addTerm(varNbVehicleTravelArc[i][j], 1);
                            IloLinearNumExpr exprY = cplex.linearNumExpr();
                            exprY.addTerm(varWhetherShortCombine[i][j], min);
                            IloConstraint constraint = cplex.addEq(exprX, exprY, "Vehicle short connection in combine arc_" + i + "_" + j);
                        }
                    }
                }
            }
        }
    }

    //this constraint is in model constraint (31)
    private void cnstChangeOverDuringDriverShortConnectionTime() throws IloException {
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (driverSchedule.whetherTwoTripSuccessive(i, j) && instance.getConnectionTime(i, j) <= instance.getShortConnectionTimeForDriver()) {
                        IloLinearNumExpr expr = cplex.linearNumExpr();
                        expr.addTerm(varNbVehicleTravelArc[i][j], 1);
                        IloRange constraint = cplex.addGe(expr, 1, "Link shortConnectionDriver");
                    }
                }
            }
        }
    }


    private void printSolutionAfterSolve() throws IloException {
        // 7. print
//        System.out.println("The mini cost of routing and scheduling is " + cplex.getObjValue());
        for (int k = 0; k < instance.getNbDepots(); k++) {
            Depot depot = instance.getDepot(k);
            if (cplex.getValue(varNbVehicleSourceDepotArc[k]) > 0.99) {
                System.out.println("Source_startingDepot_" + depot.getIndexOfDepotAsStartingPoint() + "= " + cplex.getValue(varNbVehicleSourceDepotArc[k]));
            }
            if (cplex.getValue(varNbVehicleDepotSinkArc[k]) > 0.99) {
//                System.out.println("endingDepot_" + depot.getIndexOfDepotAsEndingPoint() + "_Sink = " + cplex.getValue(varNbVehicleDepotSinkArc[k]));
            }
        }
        for (int i = 0; i < nbTrip; i++) {
            if (instance.whetherVehicleCanStartWithTrip(i)) {
                for (int k = 0; k < nbDepot; k++) {
                    Depot depot = instance.getDepot(k);
                    if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {

                        if (cplex.getValue(varNbVehicleTravelArc[depot.getIndexOfDepotAsStartingPoint()][i]) > 0.9999) {
//                            System.out.println("According to cplex number of vehicles from starting depot" + "_" + depot.getIndexOfDepotAsStartingPoint() + "_" + "trip_" + i + " = " + cplex.getValue(varNbVehicleTravelArc[depot.getIndexOfDepotAsStartingPoint()][i]));
                        }
                    }
                }
            }

            if (instance.whetherVehicleCanEndAtTrip(i)) {
                for (int k = 0; k < nbDepot; k++) {
                    Depot depot = instance.getDepot(k);
                    if (instance.getTrip(i).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                        if (cplex.getValue(varNbVehicleTravelArc[i][depot.getIndexOfDepotAsEndingPoint()]) > 0.99) {
//                            System.out.println("number of vehicles from ending Trip_" + i + "_ ending depot_" + depot.getIndexOfDepotAsEndingPoint() + " = "
//                                    + cplex.getValue(varNbVehicleTravelArc[i][depot.getIndexOfDepotAsEndingPoint()]));
                        }
                    }
                }
            }

            for (int j = 0; j < nbTrip; j++) {
                //check whether there is arc before let cplex get the value
                if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                    if (instance.getIdleTimeCostForVehicle(i, j) < Integer.MAX_VALUE) {//here pay attention: if the value is not less than infinitive, then we couldn't get the value of this variable, because it is not show up in the model
                        // System.out.println("trip_"+i+"trip_"+j);
                        if (cplex.getValue(varNbVehicleTravelArc[i][j]) >= 1) {
//                            if (i == 37 || j == 37) {
//                                System.out.println("cplex solve the trip_" + i);
//                            }
//                            System.out.println("According to cplex number of vehicle travel from trip_" + i + "_" + j + "=" + cplex.getValue(varNbVehicleTravelArc[i][j]));
                        }

                    }
                }

            }
        }


    }

    public Routes getVehicleRoutesFromCplex() throws IloException {
        // Initialize the capacity matrix
        int[][] CapacityMatrix = initializeResidualCapacityMatrixForAllTrips();
//        System.out.println("capacityMatrix" + initializeResidualCapacityMatrixForAllTrips());
        // Create a Routes object to store all generated routes
        Routes allVehicleRoutes = new Routes(instance, schedules);
        // Loop through each depot
        for (int depotIndex = 0; depotIndex < nbDepot; depotIndex++) {
            Depot depot = instance.getDepot(depotIndex);
            // Get all starting trips for this depot
//            ArrayList<Trip> startingTrips = getStartingTripsForDepot(depot);
//            // Generate routes for each starting trip
//            for (Trip startingTrip : startingTrips) {
            generateRoutesFromStartingDepot(depot, CapacityMatrix, allVehicleRoutes);
//            }

        }
        return allVehicleRoutes;
    }
//
//    private ArrayList<Trip> getStartingTripsForDepot(Depot depot) throws IloException {
//        ArrayList<Trip> startingTrips = new ArrayList<>();
//        for (int i = 0; i < nbTrip; i++) {
//            Trip trip = instance.getTrip(i);
//            if (instance.whetherVehicleCanStartWithTrip(i) && trip.getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
//                if (cplex.getValue(varNbVehicleTravelArc[depot.getIndexOfDepotAsStartingPoint()][trip.getIdOfTrip()]) > 0.99) {
//                    startingTrips.add(trip);
//                }
//            }
//        }
//        return startingTrips;
//    }

    private void generateRoutesFromStartingDepot(Depot startingDepot, int[][] CapacityMatrix, Routes allVehicleRoutes) throws IloException {
        Routes routes = new Routes(instance, schedules);
        generateRoutesFromTrip(instance, startingDepot, CapacityMatrix, routes);
        allVehicleRoutes.addAllRoutes(routes);
    }

    // Helper method to generate routes from a trip

    private void generateRoutesFromTrip(Instance instance, Depot startDepot, int[][] CapacityMatrix, Routes routes) throws IloException {
        int nbRouteFromThisDepot = 0;
        for (int i = 0; i < nbTrip; i++) {
            Trip trip = instance.getTrip(i);
//            if (instance.whetherVehicleCanStartWithTrip(trip.getIdOfTrip())) {
                nbRouteFromThisDepot = nbRouteFromThisDepot + CapacityMatrix[startDepot.getIndexOfDepotAsStartingPoint()][i];
//            }

        }
        System.out.println("in the Matrix nbRoutes from depot " + startDepot + " is " + nbRouteFromThisDepot);

        Node startDepotNode = new Node(startDepot, true);

        for (int r = 0; r < nbRouteFromThisDepot; r++) {
            Route route = new Route(instance);
            route.addTripInNodes(startDepotNode);
            int idCurrentNode = startDepot.getIndexOfDepotAsStartingPoint(); // 重置当前行程为起始行程
            boolean findNext = true;
            int loopCount = 0; // 用于限制循环次数，避免无限循环
            while (findNext) {
                findNext = false;
                for (int l = 0; l < nbNodes; l++) {
                    if (CapacityMatrix[idCurrentNode][l] >= 1) {
                        if (l < nbTrip) {
                            Node nextNode = new Node(instance.getTrip(l));
                            route.addTripInNodes(nextNode);
                            CapacityMatrix[idCurrentNode][l]--;
                            idCurrentNode = l;
                            findNext = true;
                            break;
                        }else {
                            findNext=false;
                            for (int p = 0; p < nbDepot; p++) {
                                Depot endingDepot = instance.getDepot(p);
                                int indexEndingDepot = endingDepot.getIndexOfDepotAsEndingPoint();
                                if (indexEndingDepot == l) {
                                    Node endDepotNode = new Node(endingDepot, false);
                                    route.addTripInNodes(endDepotNode);
                                }
                            }

                        }
                    }

                }
            }
            loopCount++; // 增加循环次数
//        }
//        Trip lastTrip = route.getTripsInPath().get(route.getTripsInPath().size() - 1);
//        if (instance.whetherVehicleCanEndAtTrip(lastTrip.getIdOfTrip()) == false) {
//            System.out.println("vehicle can not end at this trip_" + lastTrip);
//
//        } else {
//            for (int p = 0; p < nbDepot; p++) {
//                Depot depot = instance.getDepot(p);
//                if (depot.getIdOfCityAsDepot() == lastTrip.getIdOfEndCity()) {
//                    if (cplex.getValue(varNbVehicleTravelArc[lastTrip.getIdOfTrip()][depot.getIndexOfDepotAsEndingPoint()]) < 1) {
//                        int index = (routes.getRoutes().size() - 1);
//                        System.out.println("there have a problem for this route" + index);
//                    }
//                }
//
//            }
//            }

            // Add the completed route to the routes collection
            routes.addRoute(route);
        }
    }

    public int[][] initializeResidualCapacityMatrixForAllTrips() throws IloException {
        int[][] residualCapacityMatrix = new int[nbNodes][nbNodes];
        // 初始化残余容量矩阵为0
        for (int i = 0; i < nbNodes; i++) {
            for (int j = 0; j < nbNodes; j++) {
                residualCapacityMatrix[i][j] = 0;
            }
        }
        // 根据cplex的结果给它更改相应的值

        for (int i = 0; i < nbNodes; i++) {
            for (int j = 0; j < nbNodes; j++) {
                // normal trip to trip
                if (i < nbTrip && j < nbTrip) {
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (cplex.getValue(varNbVehicleTravelArc[i][j]) > 0.99) {
                            residualCapacityMatrix[i][j] = (int) (Math.round(cplex.getValue(varNbVehicleTravelArc[i][j])));

//                            if (residualCapacityMatrix[i][j] == 2) {
//                                System.out.println("residual Capacity ==2, Matrix i_" + i + " j_" + j + " value: " + cplex.getValue(varNbVehicleTravelArc[i][j]));
//                            } else if (residualCapacityMatrix[i][j] == 1) {
//                                System.out.println("residual Capacity ==1, Matrix i_" + i + " j_" + j + " value: " + cplex.getValue(varNbVehicleTravelArc[i][j]));
//                            }
                        }
                    }
                } else if (i < nbTrip && j >= nbTrip) {
                    Trip trip = instance.getTrip(i);
                    if (instance.whetherVehicleCanEndAtTrip(trip.getIdOfTrip())) {
                        int idEndingCity = trip.getIdOfEndCity();
                        for (int p = 0; p < nbDepot; p++) {
                            Depot depot = instance.getDepot(p);
                            int idCityAsDepot = depot.getIdOfCityAsDepot();
                            if (idEndingCity == idCityAsDepot) {
                                if (cplex.getValue(varNbVehicleTravelArc[i][depot.getIndexOfDepotAsEndingPoint()]) > 0.99) {
                                    residualCapacityMatrix[i][depot.getIndexOfDepotAsEndingPoint()] =
                                            (int) Math.round(cplex.getValue(varNbVehicleTravelArc[i][depot.getIndexOfDepotAsEndingPoint()]));
//                                    System.out.println("Check : Capacity matrix ending trip _"+ i+" to the depot value is"+residualCapacityMatrix[i][depot.getIndexOfDepotAsEndingPoint()]);
//                                    System.out.println("Check corresponding cplex"+cplex.getValue(varNbVehicleTravelArc[i][depot.getIndexOfDepotAsEndingPoint()]));
                                }
                            }
                        }
                    }

                } else if (i >= nbTrip && j < nbTrip) {
                    Trip trip = instance.getTrip(j);
                    if (instance.whetherVehicleCanStartWithTrip(trip.getIdOfTrip())) {
                        int idStartingCity = trip.getIdOfStartCity();
                        for (int p = 0; p < nbDepot; p++) {
                            Depot depot = instance.getDepot(p);
                            int idCityAsDepot = depot.getIdOfCityAsDepot();
                            if (idStartingCity == idCityAsDepot) {
                                if (cplex.getValue(varNbVehicleTravelArc[depot.getIndexOfDepotAsStartingPoint()][j]) > 0.99) {
                                    residualCapacityMatrix[depot.getIndexOfDepotAsStartingPoint()][j] =
                                            (int) Math.round(cplex.getValue(varNbVehicleTravelArc[depot.getIndexOfDepotAsStartingPoint()][j]));
//                                  reseex.getValue(varNbVehicleTravelArc[depot.getIndexOfDepotAsStartingPoint()][j]));
                                }
                            }
                        }
                    }
                }
            }
        }
        return residualCapacityMatrix;
    }


    public double getTimeInSec() {
        return timeInMilliSec / 1000;
    }


    public double getLowerBound() {
        return lowerBound;
    }

    public double getUpperBound() {
        return upperBound;
    }

    public double getGap() {
        double decimalNumber = 100 * (upperBound - lowerBound) / upperBound;
        return decimalNumber;
    }


    @Override
    public String toString() {
        return "SolverBasedOnDriverSchedule{" + '}';
    }


    public static void main(String[] args) throws IloException, IOException {
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips300_combPer0.25.txt");
        Instance instance = reader.readFile(); //这个语句将文本的内容就读出来了
        System.out.println(instance);


        SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity05_Size180_Day1_nbTrips300_combPer0.25.txt", instance);
        Schedules schedules = schedulesReader.readFile();
        System.out.println(schedules);

        SolverBasedOnDriverSchedulesWithoutConsiderChangeover solverBasedOnDriverSchedulesWithoutConsiderChangeover
                = new SolverBasedOnDriverSchedulesWithoutConsiderChangeover(instance, schedules);


        // print solution
        Routes routes = solverBasedOnDriverSchedulesWithoutConsiderChangeover.solveWithCplex();

        if (routes != null) {
            routes.printInfile("sol.txt");
        }
        System.out.println("time : " + solverBasedOnDriverSchedulesWithoutConsiderChangeover.getTimeInSec() + " s");
        System.out.println("lb : " + solverBasedOnDriverSchedulesWithoutConsiderChangeover.getLowerBound());
        System.out.println("ub : " + solverBasedOnDriverSchedulesWithoutConsiderChangeover.getUpperBound());
        System.out.println(routes);
        System.out.println(routes.getRoutes().size());
    }


}
