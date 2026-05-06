import React, { useState, useEffect } from "react";
import { collection, query, where, onSnapshot, addDoc, deleteDoc, doc, orderBy, limit } from "firebase/firestore";
import { db, serverTimestamp } from "../firebase";
import { CATEGORIES, Expense, OperationType } from "../types";
import { handleFirestoreError, cn } from "../lib/utils";
import { motion, AnimatePresence } from "motion/react";
import { Plus, Trash2, Calendar, DollarSign, Tag, Info, Filter, X, AlertCircle } from "lucide-react";
import { format } from "date-fns";

interface ExpensesProps {
  userId: string;
}

export default function Expenses({ userId }: ExpensesProps) {
  const [expenses, setExpenses] = useState<Expense[]>([]);
  const [showAddForm, setShowAddForm] = useState(false);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const q = query(
      collection(db, "users", userId, "expenses"),
      orderBy("date", "desc"),
      limit(100)
    );

    const unsubscribe = onSnapshot(q, { includeMetadataChanges: true }, (snapshot) => {
      const expenseData: Expense[] = [];
      snapshot.forEach((doc) => {
        expenseData.push({ id: doc.id, ...doc.data() } as Expense);
      });
      setExpenses(expenseData);
      setLoading(false);
    }, (error) => {
      console.error("Expenses snapshot error:", error);
      handleFirestoreError(error, OperationType.GET, `users/${userId}/expenses`);
    });

    return () => unsubscribe();
  }, [userId]);

  const handleDelete = async (id: string) => {
    if (!confirm("Are you sure you want to delete this expense?")) return;
    try {
      await deleteDoc(doc(db, "users", userId, "expenses", id));
    } catch (error) {
      handleFirestoreError(error, OperationType.DELETE, `users/${userId}/expenses/${id}`);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">Expenses</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400 font-medium">Track and manage your spending.</p>
        </div>
        <button
          onClick={() => setShowAddForm(true)}
          className="bg-indigo-600 text-white px-5 py-2.5 rounded-xl flex items-center gap-2 hover:bg-indigo-700 transition-all shadow-md shadow-indigo-200 dark:shadow-none"
        >
          <Plus size={18} />
          <span className="font-semibold text-sm">Add Transaction</span>
        </button>
      </div>

      <AnimatePresence>
        {showAddForm && (
          <ExpenseForm 
            userId={userId} 
            onClose={() => setShowAddForm(false)} 
          />
        )}
      </AnimatePresence>

      <div className="bg-white dark:bg-slate-900 rounded-2xl border border-slate-200 dark:border-slate-800 overflow-hidden shadow-sm transition-colors">
        <div className="px-6 py-4 border-b border-slate-100 dark:border-slate-800 flex items-center justify-between bg-slate-50/50 dark:bg-slate-800/50">
          <h2 className="text-xs font-bold uppercase tracking-widest text-slate-500 dark:text-slate-400">Recent Transactions</h2>
          <div className="p-1.5 bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-800 rounded-lg text-slate-400">
            <Filter size={14} />
          </div>
        </div>

        {loading ? (
          <div className="p-12 flex justify-center">
            <div className="w-6 h-6 border-2 border-slate-200 dark:border-slate-800 border-t-indigo-600 rounded-full animate-spin" />
          </div>
        ) : expenses.length === 0 ? (
          <div className="p-12 text-center">
            <div className="w-16 h-16 bg-slate-50 dark:bg-slate-800 rounded-full flex items-center justify-center mx-auto mb-4 text-slate-300 dark:text-slate-600">
              <Receipt size={32} />
            </div>
            <p className="text-slate-600 dark:text-slate-400 font-bold">No expenses yet</p>
            <p className="text-sm text-slate-400 dark:text-slate-500 mt-1">Add your first transaction to start tracking</p>
          </div>
        ) : (
          <div className="divide-y divide-slate-50 dark:divide-slate-800">
            {expenses.map((expense) => (
              <motion.div
                initial={{ opacity: 0 }}
                animate={{ opacity: 1 }}
                key={expense.id}
                className="p-5 hover:bg-slate-50 dark:hover:bg-slate-800/50 transition-colors group flex items-center justify-between"
              >
                <div className="flex items-center gap-4">
                  <div className="w-10 h-10 rounded-xl bg-slate-50 dark:bg-slate-800 flex items-center justify-center text-slate-500 dark:text-slate-400 group-hover:bg-white dark:group-hover:bg-slate-700 group-hover:border group-hover:border-slate-100 dark:group-hover:border-slate-600 shadow-sm transition-all">
                    {getCategoryIcon(expense.category)}
                  </div>
                  <div>
                    <p className="font-bold text-slate-900 dark:text-slate-100 leading-tight">{expense.description || expense.category}</p>
                    <div className="flex items-center gap-3 mt-1">
                      <span className="text-[10px] font-bold px-2 py-0.5 bg-slate-100 dark:bg-slate-800 rounded-lg text-slate-500 dark:text-slate-400 tracking-wider uppercase">
                        {expense.category}
                      </span>
                      <span className="text-[10px] font-bold text-slate-400 dark:text-slate-500 uppercase tracking-wider flex items-center gap-1">
                        <Calendar size={10} />
                        {format(new Date(expense.date), "MMM d, yyyy")}
                      </span>
                    </div>
                  </div>
                </div>
                <div className="flex items-center gap-4">
                  <p className="text-base font-bold tracking-tight text-rose-600 dark:text-rose-400">
                    -${expense.amount.toLocaleString(undefined, { minimumFractionDigits: 2 })}
                  </p>
                  <button
                    onClick={() => handleDelete(expense.id)}
                    className="p-2 text-slate-300 dark:text-slate-600 hover:text-rose-500 hover:bg-rose-50 dark:hover:bg-rose-900/20 rounded-lg transition-all opacity-0 group-hover:opacity-100"
                  >
                    <Trash2 size={16} />
                  </button>
                </div>
              </motion.div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

function ExpenseForm({ userId, onClose }: { userId: string, onClose: () => void }) {
  const [amount, setAmount] = useState("");
  const [category, setCategory] = useState(CATEGORIES[0]);
  const [date, setDate] = useState(format(new Date(), "yyyy-MM-dd"));
  const [description, setDescription] = useState("");
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!amount || !category || !date) return;
    
    setIsSubmitting(true);
    setError(null);
    try {
      const expenseData = {
        amount: parseFloat(amount),
        category,
        date: new Date(date).toISOString(),
        description,
        userId,
        createdAt: serverTimestamp(),
      };
      await addDoc(collection(db, "users", userId, "expenses"), expenseData);
      onClose();
    } catch (err: any) {
      console.error("Expense error:", err);
      setError(err.message || "Failed to add expense. Please check your connection.");
      handleFirestoreError(err, OperationType.WRITE, `users/${userId}/expenses`);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <>
      <div className="fixed inset-0 bg-black/20 backdrop-blur-sm z-50 flex items-end sm:items-center justify-center p-4 transition-all" onClick={onClose}>
        <motion.div
          initial={{ opacity: 0, scale: 0.95, y: 20 }}
          animate={{ opacity: 1, scale: 1, y: 0 }}
          exit={{ opacity: 0, scale: 0.95, y: 20 }}
          className="bg-white dark:bg-slate-900 w-full max-w-lg rounded-2xl p-8 shadow-2xl relative overflow-hidden border border-slate-200 dark:border-slate-800 transition-colors"
          onClick={e => e.stopPropagation()}
        >
          <div className="flex items-center justify-between mb-8">
            <h2 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">New Expense</h2>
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
                  className="p-4 bg-rose-50 dark:bg-rose-900/20 border border-rose-100 dark:border-rose-900/30 rounded-2xl flex items-start gap-3 overflow-hidden"
                >
                  <AlertCircle className="text-rose-500 shrink-0 mt-0.5" size={18} />
                  <p className="text-xs font-semibold text-rose-600 dark:text-rose-400">
                    {error}
                  </p>
                </motion.div>
              )}
            </AnimatePresence>

            <div className="grid grid-cols-2 gap-4">
              <div className="space-y-2 col-span-2">
                <label className="text-[10px] font-bold uppercase tracking-widest text-slate-400 dark:text-slate-500">Total Amount</label>
                <div className="relative">
                  <DollarSign className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400 dark:text-slate-500" size={24} />
                  <input
                    autoFocus
                    type="number"
                    step="0.01"
                    required
                    value={amount}
                    onChange={e => setAmount(e.target.value)}
                    placeholder="0.00"
                    className="w-full bg-slate-50 dark:bg-slate-800 border-none rounded-xl p-5 pl-12 text-3xl font-bold tracking-tight focus:ring-2 focus:ring-indigo-600 transition-all text-slate-900 dark:text-white placeholder:text-slate-300 dark:placeholder:text-slate-700"
                  />
                </div>
              </div>

              <div className="space-y-2">
                <label className="text-[10px] font-bold uppercase tracking-widest text-slate-400 dark:text-slate-500">Category</label>
                <div className="relative">
                  <Tag className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400 dark:text-slate-500" size={18} />
                  <select
                    value={category}
                    onChange={e => setCategory(e.target.value)}
                    className="w-full bg-slate-50 dark:bg-slate-800 border-none rounded-lg p-3.5 pl-12 text-sm font-semibold appearance-none focus:ring-2 focus:ring-indigo-600 transition-all text-slate-900 dark:text-white"
                  >
                    {CATEGORIES.map(c => <option key={c} value={c} className="dark:bg-slate-900">{c}</option>)}
                  </select>
                </div>
              </div>

              <div className="space-y-2">
                <label className="text-[10px] font-bold uppercase tracking-widest text-slate-400 dark:text-slate-500">Date</label>
                <div className="relative">
                  <Calendar className="absolute left-4 top-1/2 -translate-y-1/2 text-slate-400 dark:text-slate-500" size={18} />
                  <input
                    type="date"
                    required
                    value={date}
                    onChange={e => setDate(e.target.value)}
                    className="w-full bg-slate-50 dark:bg-slate-800 border-none rounded-lg p-3.5 pl-12 text-sm font-semibold focus:ring-2 focus:ring-indigo-600 transition-all text-slate-900 dark:text-white [color-scheme:light] dark:[color-scheme:dark]"
                  />
                </div>
              </div>

              <div className="space-y-2 col-span-2">
                <label className="text-[10px] font-bold uppercase tracking-widest text-slate-400 dark:text-slate-500">Description (Optional)</label>
                <div className="relative">
                  <Info className="absolute left-4 top-4 text-slate-400 dark:text-slate-500" size={18} />
                  <textarea
                    value={description}
                    onChange={e => setDescription(e.target.value)}
                    placeholder="What was this for?"
                    className="w-full bg-slate-50 dark:bg-slate-800 border-none rounded-lg p-4 pl-12 h-24 text-sm font-semibold resize-none focus:ring-2 focus:ring-indigo-600 transition-all text-slate-900 dark:text-white placeholder:text-slate-300 dark:placeholder:text-slate-700"
                  />
                </div>
              </div>
            </div>

            <button
              disabled={isSubmitting}
              className="w-full bg-indigo-600 text-white rounded-xl py-4 font-bold tracking-wide hover:bg-indigo-700 disabled:opacity-50 disabled:cursor-not-allowed transition-all shadow-md shadow-indigo-100 dark:shadow-none"
            >
              {isSubmitting ? "Adding..." : "Confirm Transaction"}
            </button>
          </form>
        </motion.div>
      </div>
    </>
  );
}

// Helpers
import { ShoppingBag, Utensils, Car, Film, HeartPulse, Zap, Home, Gift, MoreHorizontal, Receipt } from "lucide-react";

function getCategoryIcon(category: string) {
  switch (category) {
    case 'Food & Drinks': return <Utensils size={24} />;
    case 'Transport': return <Car size={24} />;
    case 'Housing': return <Home size={24} />;
    case 'Entertainment': return <Film size={24} />;
    case 'Shopping': return <ShoppingBag size={24} />;
    case 'Health': return <HeartPulse size={24} />;
    case 'Education': return <Zap size={24} />;
    case 'Gifts': return <Gift size={24} />;
    case 'Other': return <MoreHorizontal size={24} />;
    default: return <Receipt size={24} />;
  }
}
