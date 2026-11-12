# Commands and permissions

Declared by the Paper plugin descriptor (`paper/src/main/resources/plugin.yml`):

| Command | Purpose | Permission in descriptor |
|---|---|---|
| `/servers` | Open server menu | none specified |
| `/ebadmin` | Request admin panel data | none specified |
| `/ebopen <server>` | Request policy-based server opening | none specified |
| `/ebclose <server>` | Request policy-based server closing | none specified |
| `/ebschedopen <server> <seconds>` | Schedule server opening | none specified |
| `/ebschedclose <server> <seconds>` | Schedule server closing | none specified |
| `/ebschedlist` | Request schedule snapshot | none specified |
| `/ebwhitelist <add|remove|list> <server> [player]` | Manage whitelist | `eventbridge.admin` |
| `/eventsignup <eventId|next>` | Event signup | none specified |
| `/mailbox` | Open newsletter mailbox | none specified |
| `/newsletter send [title]` | Send held book as newsletter | `eventbridge.newsletter.admin` |

## Declared permission nodes

| Node | Default |
|---|---|
| `eventbridge.use` | true |
| `eventbridge.admin` | op |
| `eventbridge.newsletter.admin` | op |

**Note:** The table reflects commands and permissions declared in `plugin.yml`, not a complete security audit of runtime checks. Verify admin authorization in the command handlers before publishing for general public use.
