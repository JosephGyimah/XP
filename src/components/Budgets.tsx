import React, { useState, useEffect } from "react";
import { collection, query, onSnapshot, setDoc, doc, deleteDoc } from "firebase/firestore";
import { db, serverTimestamp } from "../firebase";
import { CATEGORIES, Budget, Expense, OperationType } from "../types";
import { handleFirestoreError, cn } from "../lib/utils";
import { motion, AnimatePresence } from "motion/react";
import { Plus, Wallet, Trash2, Edit2, X, DollarSign, Tag, TrendingUp, AlertCircle } from "lucide-react";
import { startOfMonth, endOfMonth } from "date-fns";

interface BudgetsProps {
  userId: string;
}

export default function Budgets({ userId }: BudgetsProps) {
  const [budgets, setBudgets] = useState<Budget[]>([]);
  const [expenses, setExpenses] = useState<Expense[]>([]);
  const [showAddForm, setShowAddForm] = useState(false);
  const [editingBudget, setEditingBudget] = useState<Budget | null>(null);

  useEffect(() => {
    // Fetch budgets
    const budgetsQ = query(collection(db, "users", userId, "budgets"));
    const unsubscribeBudgets = onSnapshot(budgetsQ, (snapshot) => {
      const budgetData: Budget[] = [];
      snapshot.forEach((doc) => {
        budgetData.push({ id: doc.id, ...doc.data() } as Budget);
      });
      setBudgets(budgetData);
    });

    // Fetch this month's expenses to show progress
    const start = startOfMonth(new Date()).toISOString();
    const end = endOfMonth(new Date()).toISOString();
    
    // Note: Simple filter in JS for now as complex queries need indexes
    const expensesQ = query(collection(db, "users", userId, "expenses"));
    const unsubscribeExpenses = onSnapshot(expensesQ, (snapshot) => {
      const expenseData: Expense[] = [];
      snapshot.forEach((doc) => {
        const data = doc.data() as Expense;
        if (data.date >= start && data.date <= end) {
          expenseData.push({ id: doc.id, ...data });
        }
      });
      setExpenses(expenseData);
    });

    return () => {
      unsubscribeBudgets();
      unsubscribeExpenses();
    };
  }, [userId]);

  const getSpentForCategory = (category: string) => {
    return expenses
      .filter(e => e.category === category)
      .reduce((sum, e) => sum + e.amount, 0);
  };

  const handleDelete = async (id: string) => {
    if (!confirm("Remove this budget?")) return;
    try {
      await deleteDoc(doc(db, "users", userId, "budgets", id));
    } catch (error) {
      handleFirestoreError(error, OperationType.DELETE, `users/${userId}/budgets/${id}`);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">Budgets</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400 font-medium">Plan your spending and stay on track.</p>
        </div>
        <button
          onClick={() => setShowAddForm(true)}
          className="bg-indigo-600 text-white px-5 py-2.5 rounded-xl flex items-center gap-2 hover:bg-indigo-700 transition-all shadow-md shadow-indigo-200 dark:shadow-none"
        >
          <Plus size={18} />
          <span className="font-semibold text-sm">Set Budget</span>
        </button>
      </div>

      <AnimatePresence>
        {(showAddForm || editingBudget) && (
          <BudgetForm 
            userId={userId} 
            existingBudget={editingBudget}
            onClose={() => { setShowAddForm(false); setEditingBudget(null); }} 
          />
        )}
      </AnimatePresence>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {budgets.length === 0 ? (
          <div className="md:col-span-2 bg-white dark:bg-slate-900 rounded-2xl p-12 border border-slate-200 dark:border-slate-800 text-center transition-colors">
            <div className="w-16 h-16 bg-slate-50 dark:bg-slate-800 rounded-full flex items-center justify-center mx-auto mb-4 text-slate-300 dark:text-slate-600">
              <Wallet size={32} />
            </div>
            <p className="text-slate-600 dark:text-slate-400 font-bold">No budgets set</p>
            <p className="text-sm text-slate-400 dark:text-slate-500 mt-1">Set a budget for a category to see your progress</p>
          </div>
        ) : (
          budgets.map((budget) => {
            const spent = getSpentForCategory(budget.category);
            const percent = Math.min((spent / budget.amount) * 100, 100);
            const isOver = spent > budget.amount;

            return (
              <motion.div
                layout
                key={budget.id}
                className="bg-white dark:bg-slate-900 rounded-2xl p-6 border border-slate-200 dark:border-slate-800 shadow-sm space-y-4 group transition-colors"
              >
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-3">
                    <div className="w-10 h-10 rounded-xl bg-slate-50 dark:bg-slate-800 flex items-center justify-center text-slate-400 dark:text-slate-500">
                      <TrendingUp size={20} />
                    </div>
                    <div>
                      <h3 className="font-bold text-slate-900 dark:text-slate-100">{budget.category}</h3>
                      <p className="text-[10px] text-slate-400 dark:text-slate-500 font-bold tracking-wider uppercase">Monthly Goal</p>
                    </div>
                  </div>
                  <div className="flex items-center gap-1 opacity-0 group-hover:opacity-100 transition-opacity">
                    <button onClick={() => setEditingBudget(budget)} className="p-2 text-slate-300 dark:text-slate-600 hover:text-slate-900 dark:hover:text-white hover:bg-slate-100 dark:hover:bg-slate-800 rounded-lg transition-colors">
                      <Edit2 size={16} />
                    </button>
                    <button onClick={() => handleDelete(budget.id)} className="p-2 text-slate-300 dark:text-slate-600 hover:text-rose-500 hover:bg-rose-50 dark:hover:bg-rose-900/20 rounded-lg transition-colors">
                      <Trash2 size={16} />
                    </button>
                  </div>
                </div>

                <div className="space-y-3">
                  <div className="flex justify-between items-end">
                    <p className="text-xl font-bold tracking-tight text-slate-900 dark:text-white">
                      ${spent.toLocaleString()}
                      <span className="text-xs font-semibold text-slate-300 dark:text-slate-600 ml-1">/ ${budget.amount.toLocaleString()}</span>
                    </p>
                    <p className={cn(
                      "text-[10px] font-bold px-2 py-1 rounded-lg uppercase tracking-wider", 
                      isOver 
                        ? "bg-rose-50 dark:bg-rose-900/20 text-rose-600 dark:text-rose-400" 
                        : "bg-emerald-50 dark:bg-emerald-900/20 text-emerald-600 dark:text-emerald-400"
                    )}>
                      {isOver ? "Over Limit" : `${Math.floor(100 - percent)}% Left`}
                    </p>
                  </div>
                  <div className="h-2 bg-slate-100 dark:bg-slate-800 rounded-full overflow-hidden">
                    <motion.div
                      initial={{ width: 0 }}
                      animate={{ width: `${percent}%` }}
                      className={cn("h-full rounded-full transition-colors", isOver ? "bg-rose-500" : "bg-indigo-600")}
                    />
                  </div>
                </div>
              </motion.div>
            );
          })
        )}
      </div>
    </div>
  );
}

function BudgetForm({ userId, onClose, existingBudget }: { userId: string, onClose: () => void, existingBudget?: Budget | null }) {
  const [amount, setAmount] = useState(existingBudget ? existingBudget.amount.toString() : "");
  const [category, setCategory] = useState(existingBudget ? existingBudget.category : CATEGORIES[0]);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!amount || !category) return;
    
    setIsSubmitting(true);
    setError(null);
    try {
      const budgetId = existingBudget ? existingBudget.id : category.toLowerCase().replace(/[^a-z0-9]/g, '-').replace(/-+/g, '-').replace(/^-|-$/g, '');
      const budgetData = {
        amount: parseFloat(amount),
        category,
        userId,
        updatedAt: serverTimestamp(),
      };
      await setDoc(doc(db, "users", userId, "budgets", budgetId), budgetData);
      onClose();
    } catch (err: any) {
      console.error("Budget error:", err);
      setError(err.message || "Failed to save budget. Please check your connection.");
      handleFirestoreError(err, OperationType.WRITE, `users/${userId}/budgets`);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 bg-slate-900/40 backdrop-blur-sm z-50 flex items-center justify-center p-4 transition-all" onClick={onClose}>
      <motion.div
        initial={{ scale: 0.95, opacity: 0 }}
        animate={{ scale: 1, opacity: 1 }}
        className="bg-white dark:bg-slate-900 w-full max-w-md rounded-2xl p-8 shadow-2xl relative border border-slate-200 dark:border-slate-800 transition-colors"
        onClick={e => e.stopPropagation()}
      >
        <div className="flex items-center justify-between mb-8">
          <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">{existingBudget ? "Update Budget" : "Set Category Budget"}</h2>
          <button onClick={onClose} className="p-2 hover:bg-slate-100 dark:hover:bg-slate-800 rounded-full transition-colors text-slate-400 dark:text-slate-500">
            <X size={24} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-6">
          <AnimatePresence>
            {error && (
              <motion.div 
                initial={{ opacity: 0, height: 0 }}
                animate={{ opacity: 1, height: "auto" }}
                exit={{ opacity: 0, height: 0 }}
                className="p-4 bg-rose-50 dark:bg-rose-900/20 border border-rose-100 dark:border-rose-900/30 rounded-2xl flex items-start gap-3 overflow-hidden mb-6"
              >
                <AlertCircle className="text-rose-500 shrink-0 mt-0.5" size={18} />
                <p className="text-xs font-semibold text-rose-600 dark:text-rose-400">
                  {error}
                </p>
              </motion.div>
            )}
          </AnimatePresence>

          <div className="space-y-4">
            <div className="space-y-2">
              <label className="text-[10px] font-bold uppercase tracking-widest text-slate-400 dark:text-slate-500">Category</label>
              <div className="relative">
                <Tag className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400 dark:text-slate-500" size={18} />
                <select
                  disabled={!!existingBudget}
                  value={category}
                  onChange={e => setCategory(e.target.value)}
                  className="w-full bg-slate-50 dark:bg-slate-800 border-none rounded-lg p-3.5 pl-12 text-sm font-semibold appearance-none focus:ring-2 focus:ring-indigo-600 transition-all disabled:opacity-50 text-slate-900 dark:text-white"
                >
                  {CATEGORIES.map(c => <option key={c} value={c} className="dark:bg-slate-900">{c}</option>)}
                </select>
              </div>
            </div>

            <div className="space-y-2">
              <label className="text-[10px] font-bold uppercase tracking-widest text-slate-400 dark:text-slate-500">Monthly Limit</label>
              <div className="relative">
                <DollarSign className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400 dark:text-slate-500" size={18} />
                <input
                  autoFocus
                  type="number"
                  step="0.01"
                  required
                  value={amount}
                  onChange={e => setAmount(e.target.value)}
                  placeholder="0.00"
                  className="w-full bg-slate-50 dark:bg-slate-800 border-none rounded-lg p-3.5 pl-12 text-lg font-bold tracking-tight focus:ring-2 focus:ring-indigo-600 transition-all text-slate-900 dark:text-white placeholder:text-slate-300 dark:placeholder:text-slate-700"
                />
              </div>
            </div>
          </div>

          <button
            disabled={isSubmitting}
            className="w-full bg-indigo-600 text-white rounded-xl py-4 font-bold tracking-wide hover:bg-indigo-700 disabled:opacity-50 transition-all shadow-md shadow-indigo-100 dark:shadow-none"
          >
            {isSubmitting ? "Saving..." : existingBudget ? "Update Goal" : "Create Budget"}
          </button>
        </form>
      </motion.div>
    </div>
  );
}
