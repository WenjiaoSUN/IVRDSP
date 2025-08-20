package Solver;

import Instance.Instance;
import Instance.InstanceReader;
import Solution.DriverSchedule;
import Solution.*;
import ilog.concert.*;
import ilog.cplex.IloCplex;
import Instance.Trip;
import Instance.Depot;

import java.io.IOException;

public class SolverBasedOnDriverSchedulesConsiderChangeover {
    private Instance instance;
    private Schedules schedules;
    private IloNumVar[] varNbVehicleSourceDepotArc;// here is thd depot xsp
    private IloNumVar[] varNbVehicleDepotSinkArc;// here is the depot xpt
    private IloNumVar[][] varNbVehicleTravelArc;// here is the vehicle xij
    private IloNumVar[][] varWhetherShortCombine;//  kappa ij
    private IloNumVar[][] varDriving;// ADD o i d
    private IloNumVar[][][] varChangeOver;// ADD y ij d
    private int nbVehicle;
    private int nbTrip;
    private int nbNodes;
    private int nbDepot;

    private int nbDriverInScheduleSolution;// ADD

    private IloCplex cplex;

    private double lowerBound;
    private double upperBound;

    private double timeInMilliSec;

    private int nbChangeoverSolvedByCplex;

    public SolverBasedOnDriverSchedulesConsiderChangeover(Instance instance, Schedules schedules) {
        this.instance = instance;
        this.schedules = schedules;
        this.nbVehicle = instance.getMaxNbDriverAvailable();//schedules.getSchedules().size() here we limit the nb Vehicle will not exceed the nb Driver schedules
        this.nbTrip = instance.getNbTrips();
        this.nbDepot = instance.getNbDepots();
        this.nbNodes = nbTrip + 2 * nbDepot;
        this.nbDriverInScheduleSolution = this.schedules.getSchedules().size();
        this.nbChangeoverSolvedByCplex = 0;

    }

    public Solution solveWithCplex() {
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


            //ADD0621
            cnstWorkStatusFirst();
            cnstWorkStatusSecond();
            cnstChangeVehicleBetweenNormalTrips();
            cnstDrivingTime();
            cnstOnlyOnePersonBeDrivingStatus();

            // 5. export the model
            cplex.exportModel("modelOfRoutingAndScheduling.lp");
            cplex.setParam(IloCplex.Param.TimeLimit, 3600); // limit the time to 1 hour (3600 seconds)
            cplex.setParam(IloCplex.Param.Threads, 1);
            cplex.setParam(IloCplex.Param.Emphasis.MIP, 1);
            cplex.setParam(IloCplex.Param.MIP.Tolerances.MIPGap, 1e-06);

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
                return getSolutionFromCplex();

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

        // ADD 0621 start now to integrated driver schedules information
        varDriving = new IloNumVar[nbDriverInScheduleSolution][nbTrip];
        varChangeOver = new IloNumVar[nbDriverInScheduleSolution][nbTrip][nbTrip];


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

        // add the information based on the driver schedules

        for (int d = 0; d < nbDriverInScheduleSolution; d++) {
            for (int i = 0; i < nbTrip; i++) {
                varDriving[d][i] = cplex.boolVar("o_" + d + "_" + i);
            }
        }

        for (int d = 0; d < nbDriverInScheduleSolution; d++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                int idFirst = instance.getTrip(i).getIdOfTrip();
                for (int j = 0; j < nbTrip; j++) {
                    int idSecond = instance.getTrip(j).getIdOfTrip();
                    if (driverSchedule.whetherTwoTripSuccessive(idFirst, idSecond)) {
                        varChangeOver[d][i][j] = cplex.boolVar("y_" + d + "_" + i + "_" + j);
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

        //ADD 0621 changeover cost in the objective function
        for (int d = 0; d < nbDriverInScheduleSolution; d++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                int idFirst = instance.getTrip(i).getIdOfTrip();
                for (int j = 0; j < nbTrip; j++) {
                    int idSecond = instance.getTrip(j).getIdOfTrip();
                    if (driverSchedule.whetherTwoTripSuccessive(idFirst, idSecond)) {
                        obj.addTerm(varChangeOver[d][i][j], instance.getCostForChangeOver(idFirst, idSecond));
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


    //ADD 0621 start here, we consider the changeover based on the driver schedule network
    // this constraint is about the work status, order  i then j
    private void cnstWorkStatusFirst() throws IloException {
        for (int d = 0; d < nbDriverInScheduleSolution; d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (driverSchedule.whetherTwoTripSuccessive(i, j)) {
                        IloLinearNumExpr expr = cplex.linearNumExpr();
                        expr.addTerm(varDriving[d][i], 1);
                        expr.addTerm(varChangeOver[d][i][j], -1);
                        expr.addTerm(varDriving[d][j], -1);
                        IloRange constraint = cplex.addLe(expr, 0, "staCh_F" + d);
                    }
                }
            }
        }
    }

    //ADD 0621 this changeOver constraint is about the work status second constraint, order j then i
    private void cnstWorkStatusSecond() throws IloException {
        for (int d = 0; d < nbDriverInScheduleSolution; d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (driverSchedule.whetherTwoTripSuccessive(i, j)) {
                        IloLinearNumExpr expr = cplex.linearNumExpr();
                        expr.addTerm(varDriving[d][j], 1);
                        expr.addTerm(varChangeOver[d][i][j], -1);
                        expr.addTerm(varDriving[d][i], -1);
                        IloRange constraint = cplex.addLe(expr, 0, "statusChangeover_S" + d);
                    }
                }
            }
        }
    }

    //ADD 0621  Count only same status cases change vehicle
    private void cnstChangeVehicleBetweenNormalTrips() throws IloException {
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            for (int i = 0; i < nbTrip; i++) {
                for (int j = 0; j < nbTrip; j++) {
                    if (driverSchedule.whetherTwoTripSuccessive(i, j)) {//&&(driverSchedule.whetherDriverOperate(i)==driverSchedule.whetherDriverOperate(j))
                        IloLinearNumExpr expr = cplex.linearNumExpr();
                        expr.addTerm(varDriving[d][i], 1);
                        expr.addTerm(varChangeOver[d][i][j], -1);
                        expr.addTerm(varNbVehicleTravelArc[i][j], -1);
                        IloRange constraint = cplex.addLe(expr, 0, "chNor&Nor" + d + "_" + i + "_" + j);
                    }
                }
            }
        }
    }


    // ADD 0621 this constraint is about the driving time, which is (19) in the paper
    private void cnstDrivingTime() throws IloException {
        for (int d = 0; d < schedules.getSchedules().size(); d++) {
            DriverSchedule driverSchedule = schedules.getSchedules().get(d);
            IloLinearNumExpr expr = cplex.linearNumExpr();
            for (int i = 0; i < nbTrip; i++) {
                Trip trip = instance.getTrip(i);
                if (driverSchedule.whetherTripPresent(i)) {
                    double departureTime = trip.getDepartureTime();
                    double arrivalTime = trip.getArrivalTime();
                    expr.addTerm(varDriving[d][i], (arrivalTime - departureTime));
                }
            }
            IloRange constraint = cplex.addLe(expr, instance.getMaxDrivingTime(), "D" + d + "drivingTime");
        }
    }

    // ADD 0621
    private void cnstOnlyOnePersonBeDrivingStatus() throws IloException {
        for (int i = 0; i < nbTrip; i++) {
            Trip trip = instance.getTrip(i);
            IloLinearNumExpr expr = cplex.linearNumExpr();
            for (int d = 0; d < this.schedules.getSchedules().size(); d++) {
                if (this.schedules.getSchedules().get(d).whetherTripPresent(trip.getIdOfTrip())) {
                    expr.addTerm(varDriving[d][i], 1);
                }
            }
            IloRange constraint = cplex.addEq(expr, 1, "dri_" + i);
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
                            System.out.println("According to cplex number of vehicle travel from trip_" + i + "_" + j + "=" + cplex.getValue(varNbVehicleTravelArc[i][j]));
                        }

                    }
                }

            }
        }

        //ADD 0621
        for (int d = 0; d < nbDriverInScheduleSolution; d++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(d);
            int idDriver = driverSchedule.getIdOfDriver();
            for (int i = 0; i < nbTrip; i++) {
                int idTrip = instance.getTrip(i).getIdOfTrip();
                if (driverSchedule.whetherTripPresent(idTrip)) {
                    if (cplex.getValue(varDriving[idDriver][idTrip]) > 0.99) {
                        //  System.out.println("driver_" + idDriver + "_" + idTrip + " : " + cplex.getValue(varDriving[idDriver][idTrip]));
                    }
                }

            }
        }
        //ADD 0621
        for (int d = 0; d < nbDriverInScheduleSolution; d++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(d);
            int idDriver = driverSchedule.getIdOfDriver();
            for (int i = 0; i < nbTrip; i++) {
                int idFirstTrip = instance.getTrip(i).getIdOfTrip();
                for (int j = 0; j < nbTrip; j++) {
                    int idSecondTrip = instance.getTrip(j).getIdOfTrip();
                    if (driverSchedule.whetherTwoTripSuccessive(idFirstTrip, idSecondTrip)) {
                        if (cplex.getValue(varChangeOver[idDriver][idFirstTrip][idSecondTrip]) > 0.99) {
                            this.nbChangeoverSolvedByCplex++;
                            System.out.println("changeover_" + idDriver + " perform a changeover during trip_" + idFirstTrip + "_" + idSecondTrip);
                        }
                    }

                }
            }
        }
        System.out.println("nbChangeover in  cplex: " + this.nbChangeoverSolvedByCplex);
    }

    public int getNbChangeoverSolvedByCplex() {
        return this.nbChangeoverSolvedByCplex;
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
            generateRoutesFromStartingDepot(depot, CapacityMatrix, allVehicleRoutes);
        }
        return allVehicleRoutes;

    }


    public Solution getSolutionFromCplex() throws IloException {
        // Initialize the capacity matrix
        int[][] CapacityMatrix = initializeResidualCapacityMatrixForAllTrips();
        Routes allVehicleRoutes = new Routes(instance, schedules);
        // Loop through each depot
        for (int depotIndex = 0; depotIndex < nbDepot; depotIndex++) {
            Depot depot = instance.getDepot(depotIndex);
            generateRoutesFromStartingDepot(depot, CapacityMatrix, allVehicleRoutes);
        }
        // until here we  can get all the routes by the current no index model

        System.out.println("all routes in the method of getVehicleRoute from cplex " + allVehicleRoutes);

        Solution solution = new Solution(this.instance, this.schedules);
        Routes routes = allVehicleRoutes;//this routes are the result of the cplex and flow problem solved by the algorithm

        // then  next step is tranfer the routes to the vehicle path

        //step 1 build vehicle path solution from routes
        for (int r = 0; r < routes.getNbVehicleInSolution(); r++) {
            Route route = routes.getRoutes().get(r);
            PathForVehicle pathForVehicle = new PathForVehicle(instance, r);
            for (int n = 0; n < route.getNodes().size(); n++) {
                Node node = route.getNode(n);
                if (node.getNodeType() == "trip") {
                    Trip trip = instance.getTrip(node.getId());
                    pathForVehicle.addTripInVehiclePath(trip);
                }
            }
            solution.addPathInSetForVehicle(pathForVehicle);
        }
        //step 2 build driver path solution based on the schedule and re-decide solution of cplex

        for (int s = 0; s < nbDriverInScheduleSolution; s++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(s);
            int idDriver = driverSchedule.getIdOfDriver();
            PathForDriver pathForDriver = new PathForDriver(instance, idDriver);
            for (int t = 0; t < driverSchedule.getSchedule().size(); t++) {
                TripWithWorkingStatus trip = driverSchedule.getSchedule().get(t);
                int idTrip = trip.getIdOfTrip();
                boolean whetherDriving = false;
                if (cplex.getValue(varDriving[idDriver][idTrip]) > 0.999) {
                    whetherDriving = true;
                }
                int idVehiclePerform = Integer.MAX_VALUE;

                for (int p = 0; p < solution.getPathForVehicles().size(); p++) {
                    PathForVehicle pathForVehicle1 = solution.getPathForVehicles().get(p);
                    boolean whetherTripInVehiclePath = pathForVehicle1.isPresentInPath(instance.getTrip(idTrip));
                    if (whetherTripInVehiclePath) {
                        idVehiclePerform = p;
                    }

                }
                TripWithDriveInfos tripWithDriveInfos = new TripWithDriveInfos(instance.getTrip(idTrip), idVehiclePerform, whetherDriving);
                pathForDriver.addTripInDriverPath(tripWithDriveInfos);
            }
            solution.addPathInSetForDriver(pathForDriver);
        }
        System.out.println("solution in path after put the route in the vehicle path" + solution);
        for (int d = 0; d < nbDriverInScheduleSolution; d++) {
            DriverSchedule driverSchedule = this.schedules.getSchedules().get(d);
            int idDriver = driverSchedule.getIdOfDriver();
            for (int i = 0; i < nbTrip; i++) {
                int idFirstTrip = instance.getTrip(i).getIdOfTrip();
                for (int j = 0; j < nbTrip; j++) {
                    int idSecondTrip = instance.getTrip(j).getIdOfTrip();
                    if (driverSchedule.whetherTwoTripSuccessive(idFirstTrip, idSecondTrip)) {
                        if ((cplex.getValue(varDriving[idDriver][idFirstTrip]) > 0.99) || (cplex.getValue(varDriving[idDriver][idSecondTrip]) > 0.99) ){
                            if (cplex.getValue(varChangeOver[driverSchedule.getIdOfDriver()][i][j]) > 0.999) {
                                ChangeOverInfor changeOverInfor = new ChangeOverInfor(d, instance.getTrip(i).getIdOfTrip(), instance.getTrip(j).getIdOfTrip());
                                System.out.println("changeover in solution according to cplex" + changeOverInfor);
                                solution.addChangeOverInfor(changeOverInfor);
                            }
                        }
                    }
                }
            }
        }
        return solution;
    }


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
            nbRouteFromThisDepot = nbRouteFromThisDepot + CapacityMatrix[startDepot.getIndexOfDepotAsStartingPoint()][i];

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
                        } else {
                            findNext = false;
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
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day1_nbTrips300_combPer0.15.txt");
        Instance instance = reader.readFile(); //这个语句将文本的内容就读出来了
        System.out.println(instance);


        SchedulesReader schedulesReader = new SchedulesReader("scheduleSolution_inst_nbCity05_Size180_Day1_nbTrips300_combPer0.15.txt", instance);
        Schedules schedules = schedulesReader.readFile();
        System.out.println(schedules);

        SolverBasedOnDriverSchedulesConsiderChangeover solverBasedOnDriverSchedulesConsiderChangeover
                = new SolverBasedOnDriverSchedulesConsiderChangeover(instance, schedules);


        // print solution
        Solution solution = solverBasedOnDriverSchedulesConsiderChangeover.solveWithCplex();

        if (solution != null) {
            solution.printInfile("sol.txt");
        }
        System.out.println("time : " + solverBasedOnDriverSchedulesConsiderChangeover.getTimeInSec() + " s");
        System.out.println("lb : " + solverBasedOnDriverSchedulesConsiderChangeover.getLowerBound());
        System.out.println("ub : " + solverBasedOnDriverSchedulesConsiderChangeover.getUpperBound());
//        System.out.println(routes);
        System.out.println("route size" + solution.getPathForVehicles().size());
        System.out.println("solution of the total fixed cost: " + solution.getTotalFixedCost());
        System.out.println("solution of the total idle cost: " + solution.getTotalIdleTimeCost());
        System.out.println("solution of the total changeover cost:" + solution.getTotalChangeoverCostForAllDriver());
        System.out.println("solution of assign driver on a random vehicle " + solution);

    }


}
