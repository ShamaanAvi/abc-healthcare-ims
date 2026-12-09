/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : web-client
 *  File       : NavBar.tsx
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Role-aware navigation bar: shows the links for the signed-in
 *               role, the user name and role, and a sign-out button.
 *  Design ref : TRD 12 (role-aware nav bar)
 *  Traces to  : FR4, FR14
 * ============================================================================
 */

import { NavLink, useNavigate } from 'react-router';
import { navItemsFor } from '../auth/roles';
import { useAuth } from '../auth/useAuth';
import { humanize } from '../lib/format';

/** Top bar of every signed-in page. */
export function NavBar() {
  const { session, logout } = useAuth();
  const navigate = useNavigate();
  if (!session) return null;

  const signOut = () => {
    logout('user');
    navigate('/login', { replace: true });
  };

  return (
    <header className="bg-teal-800 text-white">
      <nav aria-label="Main" className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-6 gap-y-2 px-4 py-3">
        <span className="font-semibold tracking-tight">ABC Healthcare IMS</span>
        <ul className="flex flex-wrap gap-1">
          {navItemsFor(session.role).map((item) => (
            <li key={item.to}>
              <NavLink
                to={item.to}
                end
                className={({ isActive }) =>
                  `rounded px-3 py-1.5 text-sm focus-visible:outline-2 focus-visible:outline-white ${
                    isActive ? 'bg-white/20 font-semibold' : 'hover:bg-white/10'
                  }`
                }
              >
                {item.label}
              </NavLink>
            </li>
          ))}
        </ul>
        <div className="ml-auto flex items-center gap-3 text-sm">
          <span>
            {session.username} <span className="rounded bg-white/15 px-2 py-0.5 text-xs">{humanize(session.role)}</span>
          </span>
          <button
            type="button"
            onClick={signOut}
            className="rounded border border-white/40 px-3 py-1 hover:bg-white/10 focus-visible:outline-2 focus-visible:outline-white"
          >
            Sign out
          </button>
        </div>
      </nav>
    </header>
  );
}
