package com.fedex.stats;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import com.tibco.be.model.functions.BEFunction;
import com.tibco.be.model.functions.BEPackage;
import com.tibco.be.model.functions.FunctionDomain;
import com.tibco.be.model.functions.FunctionParamDescriptor;

@BEPackage(catalog = "TIB", category = "Stats")
public class StatsHelper {

	private static ConcurrentHashMap<String, AtomicLong> counts = new ConcurrentHashMap<String, AtomicLong>();
	private static ConcurrentHashMap<String, AtomicLong> totals = new ConcurrentHashMap<String, AtomicLong>();
	private static ConcurrentHashMap<String, AtomicLong> maxValues = new ConcurrentHashMap<String, AtomicLong>();
	private static ConcurrentHashMap<String, AtomicLong> minValues = new ConcurrentHashMap<String, AtomicLong>();

	@BEFunction(name="initStats", 
		signature="void initStats(String category)", 
		params={@FunctionParamDescriptor(name="category", type="String", desc="Name of the stat catetory")}, 
		freturn=@FunctionParamDescriptor(name="", type="void", desc=""), 
		version="5.1", see="", description="add or reset a stat catagory to the statistics map", 
		cautions="", fndomain={FunctionDomain.ACTION}, example="")
	public static void initStats(String category) {
		if (null == counts.get(category)) {
			counts.put(category, new AtomicLong());
		} else {
			counts.get(category).set(0);
		}
		if (null == totals.get(category)) {
			totals.put(category, new AtomicLong());
		} else {
			totals.get(category).set(0);
		}
		if (null == maxValues.get(category)) {
			maxValues.put(category, new AtomicLong(-1));
		} else {
			maxValues.get(category).set(-1);
		}
		if (null == minValues.get(category)) {
			minValues.put(category, new AtomicLong(-1));
		} else {
			minValues.get(category).set(-1);
		}
	}

	@BEFunction(name="updateStats", 
		signature="long updateStats(String category, int executions, value)", 
		params={@FunctionParamDescriptor(name="category", type="String", desc="Name of the stat catetory"),
			@FunctionParamDescriptor(name="executions", type="long", desc="execution count"),
			@FunctionParamDescriptor(name="value", type="long", desc="value total collected during the executions")
		}, 
		freturn=@FunctionParamDescriptor(name="", type="long", desc="total number of execution counts since the last reset"), 
		version="5.1", see="", description="add execution count and values of a stat catagory to the statistics map", 
		cautions="", fndomain={FunctionDomain.ACTION}, example="")
	public static long updateStats(String category, int executions, long value) {
		if (null == counts.get(category)) {
			initStats(category);
		}
		try {
			long result = counts.get(category).addAndGet(executions);
			totals.get(category).addAndGet(value);
			if (maxValues.get(category).get() < 0
					|| maxValues.get(category).get() < value) {
				maxValues.get(category).set(value);
			}
			if (minValues.get(category).get() < 0
					|| minValues.get(category).get() > value) {
				minValues.get(category).set(value);
			}
			return result;
		} catch (Exception e) {
			return 0; // rare race conditions, simply ignore a count
		}
	}

	@BEFunction(name="getCount", 
		signature="long getCount(String category)", 
		params={@FunctionParamDescriptor(name="category", type="String", desc="Name of the stat catetory")}, 
		freturn=@FunctionParamDescriptor(name="", type="long", desc="total number of execution counts since last reset"), 
		version="5.1", see="", description="return total number of executions of a stat category since the last reset", 
		cautions="", fndomain={FunctionDomain.ACTION}, example="")
	public static long getCount(String category) {
		if (counts.get(category) != null) {
			return counts.get(category).get();
		}
		return 0;
	}

	@BEFunction(name="getTotal", 
		signature="long getTotal(String category)", 
		params={@FunctionParamDescriptor(name="category", type="String", desc="Name of the stat catetory")}, 
		freturn=@FunctionParamDescriptor(name="", type="long", desc="value total collectted since last reset"), 
		version="5.1", see="", description="return value total of a stat category collected since the last reset", 
		cautions="", fndomain={FunctionDomain.ACTION}, example="")
	public static long getTotal(String category) {
		if (totals.get(category) != null) {
			return totals.get(category).get();
		}
		return 0;
	}

	@BEFunction(name="getMax", 
		signature="long getMax(String category)", 
		params={@FunctionParamDescriptor(name="category", type="String", desc="Name of the stat catetory")}, 
		freturn=@FunctionParamDescriptor(name="", type="long", desc="max value collectted since last reset"), 
		version="5.1", see="", description="return max value of a stat category collected since the last reset", 
		cautions="", fndomain={FunctionDomain.ACTION}, example="")
	public static long getMax(String category) {
		if (maxValues.get(category) != null) {
			return maxValues.get(category).get();
		}
		return 0;
	}

	@BEFunction(name="getMin",
		signature="long getMin(String category)", 
		params={@FunctionParamDescriptor(name="category", type="String", desc="Name of the stat catetory")}, 
		freturn=@FunctionParamDescriptor(name="", type="long", desc="min value collectted since last reset"), 
		version="5.1", see="", description="return min value of a stat category collected since the last reset", 
		cautions="", fndomain={FunctionDomain.ACTION}, example="")
	public static long getMin(String category) {
		if (minValues.get(category) != null) {
			return minValues.get(category).get();
		}
		return 0;
	}

	@BEFunction(name="getAverage",
		signature="double getAverage(String category)", 
		params={@FunctionParamDescriptor(name="category", type="String", desc="Name of the stat catetory")
		}, 
		freturn=@FunctionParamDescriptor(name="", type="double", desc="average value per execution since the last reset"), 
		version="5.1", see="", description="Return average value per execution for a stat catagory.", 
		cautions="", fndomain={FunctionDomain.ACTION}, example="")
	public static double getAverage(String category) {
		if (null == counts.get(category)) {
			return 0.0;
		}
		long cnt = counts.get(category).get();
		double tot = totals.get(category).get();
		return cnt == 0 ? 0.0 : tot / cnt;
	}

	@BEFunction(name="getStat", 
		signature="String getStat(String category, long minCount, boolean reset)", 
		params={@FunctionParamDescriptor(name="category", type="String", desc="Name of the stat catetory"),
			@FunctionParamDescriptor(name="minCount", type="long", desc="do not report stat if execution count is less than this number"),
			@FunctionParamDescriptor(name="reset", type="boolean", desc="true if reset the stats after assembling the stat")
		}, 
		freturn=@FunctionParamDescriptor(name="", type="String", desc="stats since the last reset"), 
		version="5.1", see="", description="Return stats of a catagory, or null if count is less than minCount. Reset the stats if reset=true.", 
		cautions="", fndomain={FunctionDomain.ACTION}, example="")
	public synchronized static String getStat(String category, long minCount,
			boolean reset) {
		if (null == counts.get(category)
				|| counts.get(category).get() < minCount) {
			return null;
		}
		String statStr = String.format("%s count=%d, avg=%.2f, max=%d, min=%d",
				category, getCount(category), getAverage(category),
				getMax(category), getMin(category));
		if (reset) {
			initStats(category);
		}
		return statStr;
	}
	
	@BEFunction(name="allStats", 
		signature="String allStats()", 
		params={}, 
		freturn=@FunctionParamDescriptor(name="", type="String", desc="total counts and average values of all stat catagories"), 
		version="5.1", see="", description="Return counts and values of all stat catagories in comma-delimited format", 
		cautions="", fndomain={FunctionDomain.ACTION}, example="")
	public static String allStats() {
		StringBuffer buff = new StringBuffer();
		boolean empty = true;
		for (String cat : counts.keySet()) {
			String stat = String.format("%s,%d,%.2f", cat, getCount(cat),
					getAverage(cat));
			if (!empty) {
				buff.append(';');
			}
			buff.append(stat);
			empty = false;
		}
		return buff.toString();
	}

	public static void main(String[] args) throws Exception {
		String test1 = "Random";
		for (long i = 0; i < 100; i++) {
			updateStats(test1, 1, (long) (Math.random() * 1000.0F));
		}
		System.out.println(getStat(test1, 100, false));

		String test2 = "Constant";
		StatsHelper.initStats(test2);
		for (long i = 0; i < 100; i++) {
			long now = System.nanoTime();
			Thread.sleep(16);
			StatsHelper.updateStats(test2, 1, (System.nanoTime() - now)/1000000);
		}
		System.out.println(getStat(test2, 100, false));
		System.out.println("All Stats: " + allStats());

		for (long i = 0; i < 100; i++) {
			long now = System.nanoTime();
			Thread.sleep(32);
			StatsHelper.updateStats(test2, 1, (System.nanoTime() - now)/1000000);
		}
		System.out.println(getStat(test2, 200, true));
		System.out.println("All Stats: " + allStats());
	}
}
