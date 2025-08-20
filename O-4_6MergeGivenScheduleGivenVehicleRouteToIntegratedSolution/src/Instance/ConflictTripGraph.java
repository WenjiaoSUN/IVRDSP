package Instance;

import java.util.ArrayList;

public class ConflictTripGraph {
    private Instance instance;
    private ArrayList<Trip> tripNodes;

    public ConflictTripGraph(Instance instance) {
        this.instance = instance;
        this.tripNodes = instance.getConflictTrips(instance.getTripWithMaxConflict());
    }

    public void addNode(Trip trip) {
        tripNodes.add(trip);
    }

    // 获取图中所有的节点
    public ArrayList<Trip> getTripNodes() {
        return tripNodes;
    }

    // 根据短连接弧之间的冲突关系添加边
    public void addConflictEdges(ArrayList<Trip> conflictTripNodes) {
        for (int i = 0; i < conflictTripNodes.size(); i++) {
            Trip trip1 = conflictTripNodes.get(i);
            for (int j = i+1; j < conflictTripNodes.size(); j++) {
                Trip trip2 = conflictTripNodes.get(j);
                if (instance.whetherTwoTripConflict(trip1, trip2)) {
                    // 添加冲突关系到节点中
                    trip1.addConflict(trip2);
                    trip2.addConflict(trip1);
                   // System.out.println("trip conflict arc is " + " trip1_" + trip1 + " trip2_" + trip2);
                }
            }
        }
    }

    // 找到图中的最大冲突团

    //如果要根据指定的参数 m 来确定团的大小限制，你可以在 findMaxConflictClique 方法中将 limit 参数设置为 m。
    // 然后，如果找不到大小为 m 的团，就逐渐降低团的大小，直到找到一个符合条件的团为止。

    // 找到图中的最大冲突团，逐渐降低团的大小直到找到一个最大的符合条件的团
    public ArrayList<Trip> findMaxConflictClique(int m) {
        for (int limit = m; limit >= 2; limit--) {
            ArrayList<Trip> maxClique = new ArrayList<>();
            ArrayList<Trip> currentClique = new ArrayList<>();

            if (backtrack(currentClique, maxClique, limit)) {
                return maxClique;
            }
        }
        return new ArrayList<>(); // 如果没有找到符合条件的团，则返回空列表
    }

    // 回溯算法搜索最大冲突团
    private boolean backtrack(ArrayList<Trip> currentClique, ArrayList<Trip> maxClique,  int limit) {
        // If current clique size is greater than or equal to limit, return true
        if (currentClique.size() == limit) {
            maxClique.clear();
            maxClique.addAll(currentClique);
            return true;
        }
        // Iterate over trip nodes to find a valid clique
        for (Trip trip : tripNodes) {
            // Check if trip can be added to current clique
            boolean canAdd = true;
            for (Trip cliqueTrip : currentClique) {
                if (!instance.whetherTwoTripConflict(cliqueTrip, trip)) {
                    canAdd = false;
                    break;
                }
            }

            if (canAdd) {
                currentClique.add(trip);

                if (backtrack(currentClique, maxClique, limit)) {
                    return true;
                }

                currentClique.remove(currentClique.size() - 1);

            }
        }

        return false;
    }

    public static void main(String[] args) {
        // Assuming Instance class and methods are implemented
        InstanceReader reader = new InstanceReader("inst_nbCity05_Size180_Day3_nbTrips450_combPer0.25.txt");
        Instance instance = reader.readFile(); //这个语句将文本的内容就读出来了
        System.out.println(instance);

        // Example to initialize trips and conflicts
        // Trip trip1 = new Trip(); // Initialize trips and add conflicts
        // Trip trip2 = new Trip(); // Initialize trips and add conflicts
        // ... add more trips and conflicts

        ConflictTripGraph conflictTripGraph = new ConflictTripGraph(instance);

        // Add trips to the graph
        // conflictTripGraph.addNode(trip1);
        // conflictTripGraph.addNode(trip2);
        // ... add more nodes

        // Get conflict trips and add conflict edges
        Trip tripWithMaxNbConflict = instance.getTripWithMaxConflict();
        ArrayList<Trip> conflictTrips = instance.getConflictTrips(tripWithMaxNbConflict);
        conflictTrips.add(tripWithMaxNbConflict);
        System.out.println("maxNbConflict" +instance.getMaxNbConflictTrip());
        System.out.println("node in the graph is "+ conflictTrips);

        conflictTripGraph.addConflictEdges(conflictTrips);

        // Find and print the maximum conflict clique
        int maxSize = 11; // Set the initial size limit
        ArrayList<Trip> maxConflictClique = conflictTripGraph.findMaxConflictClique(maxSize);

        System.out.println("Maximum Conflict Clique:"+maxConflictClique);
        for (Trip trip : maxConflictClique) {
            System.out.println(trip);
        }

    }


}
