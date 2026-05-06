import React, { useState, useEffect, useMemo } from "react";
import { collection, query, onSnapshot, where } from "firebase/firestore";
import { db } from "../firebase";
import { Budget, Expense, OperationType, CATEGORIES } from "../types";
import { handleFirestoreError, cn } from "../lib/utils";
import { motion } from "motion/react";
import { TrendingDown, TrendingUp, DollarSign, PieChart as PieChartIcon, BarChart3, ArrowUpRight, ArrowDownRight } from "lucide-react";
import { startOfMonth, endOfMonth, eachDayOfInterval, format, isSameDay, subMonths } from "date-fns";
import { 
  BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, 
  PieChart, Pie, Cell, Legend
} from 'recharts';

interface DashboardProps {
  userId: string;
  isDarkMode: boolean;
}

const COLORS = [
  '#4F46E5', '#6366F1', '#818CF8', '#A5B4FC', '#C7D2FE', 
  '#3730A3', '#4338CA', '#94A3B8', '#F1F5F9'
];

export default function Dashboard({ userId, isDarkMode }: DashboardProps) {
  const [expenses, setExpenses] = useState<Expense[]>([]);
  const [budgets, setBudgets] = useState<Budget[]>([]);
  const [lastMonthExpenses, setLastMonthExpenses] = useState<Expense[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    // Current month range
    const start = startOfMonth(new Date()).toISOString();
    const end = endOfMonth(new Date()).toISOString();
    
    // Last month range
    const lastStart = startOfMonth(subMonths(new Date(), 1)).toISOString();
    const lastEnd = endOfMonth(subMonths(new Date(), 1)).toISOString();

    const budgetsQ = query(collection(db, "users", userId, "budgets"));
    const unsubscribeBudgets = onSnapshot(budgetsQ, (snapshot) => {
      const budgetData: Budget[] = [];
      snapshot.forEach((doc) => budgetData.push({ id: doc.id, ...doc.data() } as Budget));
      setBudgets(budgetData);
    });

    const expensesQ = query(collection(db, "users", userId, "expenses"));
    const unsubscribeExpenses = onSnapshot(expensesQ, (snapshot) => {
      const current: Expense[] = [];
      const previous: Expense[] = [];
      
      snapshot.forEach((doc) => {
        const data = doc.data() as Expense;
        const e = { id: doc.id, ...data };
        if (data.date >= start && data.date <= end) current.push(e);
        if (data.date >= lastStart && data.date <= lastEnd) previous.push(e);
      });
      
      setExpenses(current);
      setLastMonthExpenses(previous);
      setLoading(false);
    }, (error) => {
      handleFirestoreError(error, OperationType.GET, `users/${userId}/expenses`);
    });

    return () => {
      unsubscribeBudgets();
      unsubscribeExpenses();
    };
  }, [userId]);

  const totalSpent = useMemo(() => expenses.reduce((sum, e) => sum + e.amount, 0), [expenses]);
  const lastMonthTotal = useMemo(() => lastMonthExpenses.reduce((sum, e) => sum + e.amount, 0), [lastMonthExpenses]);
  
  const diffPercent = lastMonthTotal > 0 
    ? Math.round(((totalSpent - lastMonthTotal) / lastMonthTotal * 100))
    : 0;

  const categoryData = useMemo(() => {
    const data: { name: string; value: number }[] = [];
    CATEGORIES.forEach(cat => {
      const amount = expenses.filter(e => e.category === cat).reduce((sum, e) => sum + e.amount, 0);
      if (amount > 0) data.push({ name: cat, value: amount });
    });
    return data;
  }, [expenses]);

  const dailyData = useMemo(() => {
    const days = eachDayOfInterval({
      start: startOfMonth(new Date()),
      end: new Date() < endOfMonth(new Date()) ? new Date() : endOfMonth(new Date())
    });

    return days.map(day => {
      const amount = expenses
        .filter(e => isSameDay(new Date(e.date), day))
        .reduce((sum, e) => sum + e.amount, 0);
      return {
        date: format(day, "MMM d"),
        amount
      };
    });
  }, [expenses]);

  if (loading) return null;

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-3xl font-bold tracking-tight text-slate-900 dark:text-white">Overview</h1>
        <p className="text-slate-500 dark:text-slate-400 font-medium">Your financial health at a glance.</p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
        <StatCard 
          title="Total Spent" 
          value={`$${totalSpent.toLocaleString()}`}
          sub={diffPercent > 0 ? `+${diffPercent}% from last month` : `${diffPercent}% from last month`}
          isNegative={Number(diffPercent) > 0}
          icon={<DollarSign size={24} />}
        />
        <StatCard 
          title="Active Budgets" 
          value={budgets.length.toString()}
          sub={`${budgets.length > 0 ? budgets.filter(b => expenses.filter(e => e.category === b.category).reduce((s, e) => s + e.amount, 0) > b.amount).length : 0} over limit`}
          isNegative={budgets.some(b => expenses.filter(e => e.category === b.category).reduce((s, e) => s + e.amount, 0) > b.amount)}
          icon={<PieChartIcon size={24} />}
        />
        <StatCard 
          title="Transactions" 
          value={expenses.length.toString()}
          sub="Recorded this month"
          icon={<BarChart3 size={24} />}
        />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Daily Spending Chart */}
        <div className="bg-white dark:bg-slate-900 rounded-2xl p-8 border border-slate-200 dark:border-slate-800 shadow-sm overflow-hidden transition-colors">
          <h3 className="text-lg font-bold mb-6 flex items-center gap-2 text-slate-900 dark:text-slate-100">
            <TrendingUp size={20} className="text-slate-400" />
            Spending Trend
          </h3>
          <div className="h-[300px] w-full">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={dailyData}>
                <CartesianGrid strokeDasharray="3 3" vertical={false} stroke={isDarkMode ? '#1e293b' : '#f1f5f9'} />
                <XAxis 
                  dataKey="date" 
                  axisLine={false} 
                  tickLine={false} 
                  tick={{ fontSize: 10, fill: '#94a3b8', fontWeight: 600 }}
                  interval="preserveStartEnd"
                />
                <YAxis 
                  axisLine={false} 
                  tickLine={false} 
                  tick={{ fontSize: 10, fill: '#94a3b8', fontWeight: 600 }}
                />
                <Tooltip 
                  cursor={{ fill: isDarkMode ? '#1e293b' : '#f8fafc' }}
                  contentStyle={{ 
                    backgroundColor: isDarkMode ? '#0f172a' : '#ffffff',
                    borderRadius: '12px', 
                    border: isDarkMode ? '1px solid #1e293b' : '1px solid #e2e8f0', 
                    boxShadow: '0 4px 6px -1px rgb(0 0 0 / 0.1)' 
                  }}
                  itemStyle={{ color: isDarkMode ? '#f1f5f9' : '#0f172a' }}
                />
                <Bar dataKey="amount" fill="#4f46e5" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </div>

        {/* Category Breakdown Chart */}
        <div className="bg-white dark:bg-slate-900 rounded-2xl p-8 border border-slate-200 dark:border-slate-800 shadow-sm overflow-hidden transition-colors">
          <h3 className="text-lg font-bold mb-6 flex items-center gap-2 text-slate-900 dark:text-slate-100">
            <PieChartIcon size={20} className="text-slate-400" />
            Category Mix
          </h3>
          <div className="h-[300px] w-full">
            {categoryData.length === 0 ? (
              <div className="h-full flex flex-col items-center justify-center text-slate-400">
                <PieChartIcon size={48} strokeWidth={1} />
                <p className="mt-2 text-sm font-medium">Waiting for transactions...</p>
              </div>
            ) : (
              <ResponsiveContainer width="100%" height="100%">
                <PieChart>
                  <Pie
                    data={categoryData}
                    cx="50%"
                    cy="50%"
                    innerRadius={60}
                    outerRadius={80}
                    paddingAngle={5}
                    dataKey="value"
                  >
                    {categoryData.map((entry, index) => (
                      <Cell key={`cell-${index}`} fill={COLORS[index % COLORS.length]} />
                    ))}
                  </Pie>
                  <Tooltip 
                    contentStyle={{ 
                      backgroundColor: isDarkMode ? '#0f172a' : '#ffffff',
                      borderRadius: '12px', 
                      border: isDarkMode ? '1px solid #1e293b' : '1px solid #e2e8f0'
                    }}
                  />
                  <Legend 
                    layout="vertical" 
                    verticalAlign="middle" 
                    align="right"
                    iconType="circle"
                    wrapperStyle={{ fontSize: '12px', fontWeight: 600 }}
                  />
                </PieChart>
              </ResponsiveContainer>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}

function StatCard({ title, value, sub, icon, isNegative }: { title: string; value: string; sub: string; icon: React.ReactNode; isNegative?: boolean }) {
  return (
    <motion.div
      whileHover={{ y: -4 }}
      className="bg-white dark:bg-slate-900 rounded-2xl p-8 border border-slate-200 dark:border-slate-800 shadow-sm space-y-4 transition-colors"
    >
      <div className="flex items-center justify-between">
        <div className="w-12 h-12 bg-indigo-50 dark:bg-indigo-900/30 rounded-xl flex items-center justify-center text-indigo-600 dark:text-indigo-400">
          {icon}
        </div>
        {isNegative !== undefined && (
          <div className={cn(
            "flex items-center gap-1 text-[10px] font-bold uppercase tracking-wider px-2 py-1 rounded-full", 
            isNegative 
              ? "bg-rose-50 dark:bg-rose-900/20 text-rose-600 dark:text-rose-400" 
              : "bg-emerald-50 dark:bg-emerald-900/20 text-emerald-600 dark:text-emerald-400"
          )}>
            {isNegative ? <ArrowUpRight size={14} /> : <ArrowDownRight size={14} />}
            {isNegative ? "High" : "Low"}
          </div>
        )}
      </div>
      <div>
        <p className="text-[10px] font-bold text-slate-400 dark:text-slate-500 uppercase tracking-widest leading-none">{title}</p>
        <h2 className="text-2xl font-bold tracking-tight mt-2 text-slate-900 dark:text-white">{value}</h2>
        <p className="text-xs text-slate-500 dark:text-slate-400 mt-2 font-medium">{sub}</p>
      </div>
    </motion.div>
  );
}
