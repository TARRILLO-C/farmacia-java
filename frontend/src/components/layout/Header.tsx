'use client';

import React, { useState, useEffect, useRef } from 'react';
import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import {
  Menu,
  Search,
  Bell,
  LogOut,
  User,
  Shield,
  ChevronDown,
  X,
  CheckCircle2,
  SlidersHorizontal,
} from 'lucide-react';
import { removeAuthToken, USER_STORAGE_KEY } from '@/services/api';
import { logout, getStoredUser } from '@/services/authService';
import { Usuario } from '@/types';

import { SidebarTrigger } from '@/components/ui/sidebar';
import { Separator } from '@/components/ui/separator';
import { useHeader } from '@/components/layout/HeaderContext';

interface HeaderProps {
  onToggleSidebar?: () => void;
}

const MODULE_TITLES: Record<string, { title: string; subtitle: string }> = {
  '/dashboard': {
    title: 'Dashboard',
    subtitle: 'Resumen operativo y métricas en tiempo real',
  },
  '/dashboard/pos': {
    title: 'Punto de Venta (POS)',
    subtitle: 'Emisión de boletas, facturas y ventas en mostrador',
  },
  '/dashboard/inventario': {
    title: 'Inventario y Fármacos',
    subtitle: 'Control de existencias, lotes y vencimientos',
  },
  '/dashboard/productos': {
    title: 'Gestión de Productos e Inventario',
    subtitle: 'Control de existencias, lotes y vencimientos',
  },
  '/dashboard/categorias': {
    title: 'Categorías',
    subtitle: 'Organización y clasificación farmacéutica',
  },
  '/dashboard/clientes': {
    title: 'Clientes',
    subtitle: 'Padrón de beneficiarios y clientes regulares',
  },
  '/dashboard/metodos-pago': {
    title: 'Métodos de Pago',
    subtitle: 'Formas de pago disponibles en el Punto de Venta',
  },
  '/dashboard/proveedores': {
    title: 'Proveedores',
    subtitle: 'Directorio de laboratorios y distribuidores farmacéuticos',
  },
  '/dashboard/usuarios': {
    title: 'Usuarios',
    subtitle: 'Control de cuentas y acceso al sistema',
  },
  '/dashboard/permisos': {
    title: 'Gestión de Permisos',
    subtitle: 'Asignación de privilegios y módulos por usuario',
  },
  '/dashboard/configuracion': {
    title: 'Configuración',
    subtitle: 'Personalización de identidad, logo y sliders de portada',
  },
  '/dashboard/ventas': {
    title: 'Historial de Ventas',
    subtitle: 'Auditoría de transacciones y recibos emitidos',
  },
  '/dashboard/reportes': {
    title: 'Reportes y Métricas',
    subtitle: 'Análisis de ventas, rentabilidad y demanda',
  },
};

export const Header: React.FC<HeaderProps> = ({ onToggleSidebar }) => {
  const pathname = usePathname();
  const router = useRouter();

  const { actions, badge, customTitle, customSubtitle } = useHeader();

  const [searchQuery, setSearchQuery] = useState('');
  const [userDropdownOpen, setUserDropdownOpen] = useState(false);
  const [actionsDropdownOpen, setActionsDropdownOpen] = useState(false);

  const [currentUser, setCurrentUser] = useState<Usuario | null>(null);

  const dropdownRef = useRef<HTMLDivElement>(null);
  const actionsDropdownRef = useRef<HTMLDivElement>(null);

  // Cerrar dropdown de acciones al navegar
  useEffect(() => {
    setActionsDropdownOpen(false);
  }, [pathname]);

  // Obtener usuario autenticado desde almacenamiento seguro en cliente
  useEffect(() => {
    const user = getStoredUser();
    if (user) {
      setCurrentUser(user);
    }
  }, []);

  // Cerrar dropdowns al hacer click fuera
  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (
        dropdownRef.current &&
        !dropdownRef.current.contains(event.target as Node)
      ) {
        setUserDropdownOpen(false);
      }
      if (
        actionsDropdownRef.current &&
        !actionsDropdownRef.current.contains(event.target as Node)
      ) {
        setActionsDropdownOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const handleLogout = () => {
    logout();
  };

  // Determinar título del módulo activo
  const activeModule =
    MODULE_TITLES[pathname] || {
      title: 'Sistema de Gestión Farmacéutica',
      subtitle: 'Plataforma administrativa',
    };

  return (
    <header className="sticky top-0 z-30 flex items-center justify-between h-16 px-4 md:px-8 bg-[#f4f6fa]/95 backdrop-blur-md border-b border-slate-200/50 transition-all">
      {/* Lado Izquierdo: Botón Hamburguesa Móvil + Título + Badge Dinámico */}
      <div className="flex items-center gap-3 md:gap-4 shrink-0">
        <SidebarTrigger className="h-8.5 w-8.5 text-slate-700 hover:text-slate-900 bg-white hover:bg-slate-50 border border-slate-200 shadow-2xs rounded-xl cursor-pointer shrink-0" />
        <Separator orientation="vertical" className="h-5 hidden sm:block bg-slate-200 shrink-0" />

        <div className="flex items-center gap-2.5 shrink-0 whitespace-nowrap">
          <h1 className="text-base md:text-lg font-bold text-slate-800 tracking-tight whitespace-nowrap">
            {customTitle || activeModule.title}
          </h1>
          {badge}
        </div>
      </div>

      {/* Lado Central / Derecho: Buscador + Desplegable de Acciones + Notificaciones + Perfil */}
      <div className="flex items-center gap-2 sm:gap-3 md:gap-4">
        {/* Buscador Rápido Global */}
        <div className="relative hidden md:block w-48 lg:w-64 xl:w-72">
          <div className="absolute inset-y-0 left-0 flex items-center pl-3.5 pointer-events-none text-slate-400">
            <Search className="w-4 h-4" />
          </div>
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Buscar fármaco, código o cliente..."
            className="w-full pl-10 pr-9 py-2 text-sm bg-white hover:bg-slate-50/80 focus:bg-white text-slate-800 placeholder-slate-400 rounded-xl border border-slate-200/80 shadow-2xs focus:border-[#d946ef] focus:ring-2 focus:ring-[#d946ef]/10 outline-hidden transition-all duration-200"
          />
          {searchQuery && (
            <button
              onClick={() => setSearchQuery('')}
              className="absolute inset-y-0 right-0 flex items-center pr-3 text-slate-400 hover:text-slate-600"
            >
              <X className="w-4 h-4" />
            </button>
          )}
        </div>

        {/* Desplegable Dinámico de Acciones del Módulo */}
        {actions && (
          <div className="relative" ref={actionsDropdownRef}>
            <button
              type="button"
              onClick={() => setActionsDropdownOpen(!actionsDropdownOpen)}
              className="flex items-center gap-2 px-3 py-2 rounded-xl bg-white hover:bg-slate-50 text-slate-700 border border-slate-200/80 shadow-2xs font-semibold text-xs transition-colors cursor-pointer"
            >
              <SlidersHorizontal className="w-3.5 h-3.5 text-[#d946ef]" />
              <span className="hidden sm:inline">Acciones</span>
              <ChevronDown
                className={`w-3.5 h-3.5 text-slate-400 transition-transform duration-200 ${
                  actionsDropdownOpen ? 'rotate-180 text-[#d946ef]' : ''
                }`}
              />
            </button>

            {/* Menú Flotante de Acciones */}
            {actionsDropdownOpen && (
              <div
                className="absolute right-0 mt-2 min-w-[210px] max-w-xs bg-white rounded-2xl shadow-xl border border-slate-200 p-2.5 z-50 animate-in fade-in slide-in-from-top-2 duration-150"
              >
                <div className="px-2 py-1.5 mb-1.5 border-b border-slate-100 flex items-center justify-between">
                  <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400">
                    Opciones del Módulo
                  </span>
                </div>
                <div
                  className="flex flex-col gap-2 [&_button]:w-full [&_button]:justify-center [&_a]:w-full"
                  onClick={() => setActionsDropdownOpen(false)}
                >
                  {actions}
                </div>
              </div>
            )}
          </div>
        )}

        {actions && <div className="h-6 w-px bg-slate-200 hidden sm:block" />}

        {/* Campana de Notificaciones */}
        <div className="relative">
          <button
            type="button"
            aria-label="Notificaciones"
            className="relative p-2.5 text-slate-600 hover:text-slate-900 bg-white hover:bg-slate-50 rounded-xl border border-slate-200/80 transition-colors shadow-2xs"
          >
            <Bell className="w-4 h-4" />
            <span className="absolute top-1.5 right-1.5 w-2 h-2 bg-[#d946ef] rounded-full ring-2 ring-white"></span>
          </button>
        </div>

        {/* Separador vertical */}
        <div className="h-7 w-px bg-slate-200 hidden sm:block" />

        {/* Perfil de Usuario con Dropdown */}
        {currentUser ? (
          <div className="relative" ref={dropdownRef}>
            <button
              type="button"
              onClick={() => setUserDropdownOpen(!userDropdownOpen)}
              className="flex items-center gap-3 p-1.5 pr-2.5 rounded-xl hover:bg-white transition-colors border border-transparent hover:border-slate-200 shadow-2xs"
            >
              {/* Avatar */}
              <div className="w-8.5 h-8.5 rounded-xl bg-gradient-to-tr from-[#00b0ff] to-[#0070ff] text-white flex items-center justify-center font-bold text-xs shadow-xs">
                {currentUser.nombre ? currentUser.nombre.charAt(0).toUpperCase() : (currentUser.username ? currentUser.username.charAt(0).toUpperCase() : 'U')}
              </div>

              {/* Info de Usuario */}
              <div className="hidden md:flex flex-col text-left">
                <span className="text-xs font-bold text-slate-800 leading-tight">
                  {currentUser.nombre} {currentUser.apellido || ''}
                </span>
                <div className="flex items-center gap-1 mt-0.5">
                  <span className="inline-flex items-center gap-0.5 text-[10px] font-semibold px-1.5 py-0.2 rounded-md bg-[#319795]/10 text-[#287e7c] uppercase">
                    <Shield className="w-2.5 h-2.5" />
                    {currentUser.rol || 'USUARIO'}
                  </span>
                </div>
              </div>

              <ChevronDown className="w-4 h-4 text-slate-400 ml-0.5 hidden sm:block" />
            </button>

            {/* Menú Desplegable */}
            {userDropdownOpen && (
              <div className="absolute right-0 mt-2 w-64 bg-white rounded-2xl shadow-xl border border-slate-200 py-2 z-50 animate-in fade-in slide-in-from-top-2 duration-150">
                {/* Detalle encabezado del menú */}
                <div className="px-4 py-3 border-b border-slate-100 bg-slate-50/50">
                  <p className="text-xs font-semibold text-slate-500 uppercase tracking-wider">
                    Sesión activa
                  </p>
                  <p className="text-sm font-bold text-[#1a365d] truncate">
                    {currentUser.nombre} {currentUser.apellido || ''}
                  </p>
                  <p className="text-xs text-slate-500 truncate">
                    {currentUser.email || `@${currentUser.username}`}
                  </p>
                  <div className="mt-2 flex items-center gap-1.5 text-xs text-emerald-600 font-medium">
                    <CheckCircle2 className="w-3.5 h-3.5" />
                    <span>Caja Abierta & Conectada</span>
                  </div>
                </div>

                {/* Opciones del menú */}
                <div className="p-1 space-y-0.5">
                  <div className="px-3 py-2 text-xs text-slate-600 flex items-center gap-2.5 rounded-lg hover:bg-slate-100 cursor-pointer transition-colors">
                    <User className="w-4 h-4 text-slate-400" />
                    <span>Mi Cuenta (@{currentUser.username})</span>
                  </div>
                </div>

                <div className="border-t border-slate-100 p-1">
                  <button
                    type="button"
                    onClick={handleLogout}
                    className="w-full flex items-center gap-2.5 px-3 py-2 text-xs font-semibold text-rose-600 hover:bg-rose-50 rounded-lg transition-colors text-left"
                  >
                    <LogOut className="w-4 h-4" />
                    <span>Cerrar Sesión</span>
                  </button>
                </div>
              </div>
            )}
          </div>
        ) : (
          <Link
            href="/login"
            className="text-xs font-bold px-3 py-2 rounded-xl bg-[#1a365d] text-white hover:bg-[#2a4365] transition-colors shadow-xs"
          >
            Iniciar Sesión
          </Link>
        )}
      </div>
    </header>
  );
};

