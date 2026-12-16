"use client"

import * as React from "react"
import { Dialog as DialogPrimitive } from "@base-ui/react/dialog"
import { cn } from "cn"

const Dialog = DialogPrimitive.Root

const DialogTitle = DialogPrimitive.Title

const DialogDescription = DialogPrimitive.Description

const DialogClose = DialogPrimitive.Close

// variant "sheet": bottom sheet on mobile, centered modal from sm. variant "center": always centered.
function DialogContent({
  className,
  variant = "sheet",
  ...props
}: DialogPrimitive.Popup.Props & { variant?: "sheet" | "center" }) {
  return (
    <DialogPrimitive.Portal>
      <DialogPrimitive.Backdrop className="fixed inset-0 z-50 bg-slate-900/60" />
      <DialogPrimitive.Popup
        data-slot="dialog-content"
        className={cn(
          "fixed z-50 max-h-[90vh] overflow-y-auto bg-background p-4 shadow-xl outline-none",
          variant === "sheet"
            ? "inset-x-0 bottom-0 rounded-t-2xl sm:inset-auto sm:top-1/2 sm:left-1/2 sm:w-[28rem] sm:max-w-[calc(100%-2rem)] sm:-translate-x-1/2 sm:-translate-y-1/2 sm:rounded-xl"
            : "top-1/2 left-1/2 w-[20.5rem] max-w-[calc(100%-2rem)] -translate-x-1/2 -translate-y-1/2 rounded-xl",
          className
        )}
        {...props}
      />
    </DialogPrimitive.Portal>
  )
}

export { Dialog, DialogContent, DialogTitle, DialogDescription, DialogClose }
