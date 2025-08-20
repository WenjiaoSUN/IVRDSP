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
            nbVehicle = this.schedules.getSchedules().size();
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
        for (int v = 0; v < nbVehicle; v++) {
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
//                System.out.println("Source_startingDepot_" + depot.getIndexOfDepotAsStartingPoint() + "= " + cplex.getValue(varNbVehicleSourceDepotArc[k]));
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
//                            System.out.println("number of vehicles from starting depot" + "_" + depot.getIndexOfDepotAsStartingPoint() + "_" + "trip_" + i + " = " + cplex.getValue(varNbVehicleTravelArc[depot.getIndexOfDepotAsStartingPoint()][i]));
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
                        if (cplex.getValue(varNbVehicleTravelArc[i][j]) > 0.999) {
//                            System.out.println("number of vehicle travel from trip_" + i + "_" + j + "=" + cplex.getValue(varNbVehicleTravelArc[i][j]));
                        }

                    }
                }

            }
        }


    }



    private Routes getVehicleRoutesFromCplex() throws IloException {
        Routes allVehicleRoutes = new Routes(instance, schedules);

        for (int depotIndex = 0; depotIndex < nbDepot; depotIndex++) {
            Depot depot = instance.getDepot(depotIndex);
            int[][] CapacityMatrix = this.initializeResidualCapacityMatrix((depot));
            int nbVehicleFromGivenDepot = (int)Math.round(cplex.getValue(varNbVehicleSourceDepotArc[depotIndex]));
            int nbRouteSetForGivenDepot=0;
            if (nbVehicleFromGivenDepot> 0.99) {
                int roundedNbVehicleFromDepot_k = (int) Math.round(nbVehicleFromGivenDepot);
                for (int routeIndex = 0; routeIndex < roundedNbVehicleFromDepot_k; routeIndex++) {
                    Route route = new Route(instance);
                    int idFirstTrip = Integer.MAX_VALUE;
                    int nbRouteFromFirstTrip = Integer.MAX_VALUE;

                    // Find the first trip for the vehicle
                    for (int i = 0; i < nbTrip; i++) {
                        if (instance.whetherVehicleCanStartWithTrip(i)) {
                            Trip trip_i = instance.getTrip(i);
                            if (trip_i.getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                                if (CapacityMatrix[depot.getIndexOfDepotAsStartingPoint()][i] > 0) {
                                    idFirstTrip = trip_i.getIdOfTrip();
                                    route.addTripInVehiclePath(instance.getTrip(idFirstTrip));
                                      CapacityMatrix[depot.getIndexOfDepotAsStartingPoint()][i] = CapacityMatrix[depot.getIndexOfDepotAsStartingPoint()][i] - 1;
                                    break; // Found the first trip, exit loop
                                }
                            }
                        }
                    }

                    // find the other trips for that vehicle
                    int currentTrip = idFirstTrip;
                    boolean findNextTrip = true;
                    while (findNextTrip){
                        findNextTrip=false;
                        for (int l = 0; l < this.nbTrip; l++) {
                            if (instance.getConnectionTimeAfterClearNonValidArc(currentTrip, l) <= instance.getMaxPlanTime()) {
                                if (instance.getIdleTimeCostForVehicle(currentTrip, l) < Integer.MAX_VALUE) {
                                    if (CapacityMatrix[currentTrip][l]> 0.99) {
                                        route.addTripInVehiclePath(instance.getTrip(l));
                                        CapacityMatrix[currentTrip][l] = CapacityMatrix[currentTrip][l] - 1;
                                        currentTrip = l;
                                        findNextTrip = true;
                                    }
                                }
                            }

                        }
                    }
                    allVehicleRoutes.addRoute(route);
                }
            }
        }
        return allVehicleRoutes;
    }



    public int[][] initializeResidualCapacityMatrix(Depot depot) throws IloException {
        int[][] residualCapacityMatrix = new int[nbNodes][nbNodes];
        // 初始化残余容量矩阵为0
        for (int i = 0; i < nbNodes; i++) {
            for (int j = 0; j < nbNodes; j++) {
                residualCapacityMatrix[i][j] = 0;
            }
        }
        //根据cplex的结果给它更改相应的值
        for (int i = 0; i < nbNodes; i++) {
            for (int j = 0; j < nbNodes; j++) {
                if (i < nbTrip && j < nbTrip) {
                    // normal trip to trip
                    if (instance.getConnectionTimeAfterClearNonValidArc(i, j) <= instance.getMaxPlanTime()) {
                        if (cplex.getValue(varNbVehicleTravelArc[i][j]) > 0.99) {
                            residualCapacityMatrix[i][j] = (int) (Math.round(cplex.getValue(varNbVehicleTravelArc[i][j])));
                            //System.out.println("residual Capacity Matrix " + cplex.getValue(varNbVehicleTravelArc[i][j]));
                        }
                    }

                    // depot to starting trips
                    if (instance.whetherVehicleCanStartWithTrip(i)) {
                        if (instance.getTrip(i).getIdOfStartCity() == depot.getIdOfCityAsDepot()) {
                            if (cplex.getValue(varNbVehicleTravelArc[depot.getIndexOfDepotAsStartingPoint()][i]) > 0.99) {
                                residualCapacityMatrix[depot.getIndexOfDepotAsStartingPoint()][i] = (int) (Math.round(cplex.getValue(varNbVehicleTravelArc[depot.getIndexOfDepotAsStartingPoint()][i])));
                                //System.out.println(" residual Capacity Matrix for starting depot " + cplex.getValue(varNbVehicleTravelArc[depot.getIndexOfDepotAsStartingPoint()][i]));
                            }
                        }

                    }
                    // ending trip to ending depot
                    if (instance.whetherVehicleCanEndAtTrip(j)) {
                        if (instance.getTrip(j).getIdOfEndCity() == depot.getIdOfCityAsDepot()) {
                            if (cplex.getValue(varNbVehicleTravelArc[j][depot.getIndexOfDepotAsEndingPoint()]) > 0.99) {
                                residualCapacityMatrix[j][depot.getIndexOfDepotAsEndingPoint()] = (int) (Math.round(cplex.getValue(varNbVehicleTravelArc[j][depot.getIndexOfDepotAsEndingPoint()])));
                                //System.out.println(" residual Capacity Matrix for ending depot " + cplex.getValue(varNbVehicleTravelArc[j][depot.getIndexOfDepotAsEndingPoint()]));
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
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day3_nbTrips450_combPer0.25.txt");
        Instance instance = reader.readFile(); //这个语句将文本的内容就读出来了
        System.out.println(instance);


        SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity05_Size180_Day3_nbTrips450_combPer0.25.txt", instance);
        Schedules schedules = schedulesReader.readFile();
        System.out.println(schedules);

        SolverBasedOnDriverSchedulesWithoutConsiderChangeover solverBasedOnDriverSchedulesWithoutConsiderChangeover
                = new SolverBasedOnDriverSchedulesWithoutConsiderChangeover(instance, schedules);


        // print solution
        Routes routes = solverBasedOnDriverSchedulesWithoutConsiderChangeover.solveWithCplex();

        if (routes != null) {

            routes.printInfile("sol.txt");
            System.out.println(routes);
        }
        System.out.println("time : " + solverBasedOnDriverSchedulesWithoutConsiderChangeover.getTimeInSec() + " s");
        System.out.println("lb : " + solverBasedOnDriverSchedulesWithoutConsiderChangeover.getLowerBound());
        System.out.println("ub : " + solverBasedOnDriverSchedulesWithoutConsiderChangeover.getUpperBound());

    }


}
